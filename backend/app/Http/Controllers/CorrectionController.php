<?php

namespace App\Http\Controllers;

use App\Http\Requests\CorrectionRequest;
use App\Services\InventoryOperation;
use DateTimeInterface;
use Illuminate\Http\JsonResponse;
use Illuminate\Support\Facades\DB;

// 入庫の訂正を受け付け、元の履歴を残したまま差分を現在庫に反映する。
class CorrectionController extends Controller
{
    private const MAX_QUANTITY = 2147483647; // 在庫数量に使うMySQLの符号付きINTの上限。

    // 管理者かどうかと入力の形式は、CorrectionRequest が先に確認している。
    public function store(CorrectionRequest $request, InventoryOperation $operations): JsonResponse
    {
        $validated = $request->validated();
        // 再送で数値が文字列として届いても同じ値として比較できるよう、整数にそろえる。
        $payload = [
            'corrected_quantity' => (int) $validated['corrected_quantity'],
            'correction_reason' => $validated['correction_reason'],
            'expected_version' => (int) $validated['expected_version'],
            'original_transaction_id' => (int) $validated['original_transaction_id'],
        ];

        // 処理済みIDなら前回の結果が返る。初回だけ correct() に進む。
        return $operations->run(
            $validated['operation_id'],
            (int) $request->user()->id,
            'correct',
            $payload,
            fn ($operationId, $now) => $this->correct($operationId, $payload, $now),
        );
    }

    private function correct(string $operationId, array $payload, DateTimeInterface $now): JsonResponse
    {
        // hは在庫履歴、oは在庫操作。履歴の操作IDから入庫・出庫などの区分を確認する。
        $original = DB::table('t_inventory_transactions as h')
            ->join('t_inventory_operations as o', 'o.id', '=', 'h.operation_id')
            ->where('h.id', $payload['original_transaction_id'])
            ->sharedLock()
            ->first(['h.id', 'h.inventory_id', 'h.quantity_change', 'o.operation_type']);

        if ($original?->operation_type !== 'in') {
            return $this->error('INVALID_CORRECTION_TARGET', '元の入庫履歴を指定してください。', 422);
        }

        // 対象の在庫行を確保し、トランザクションが終わるまで他の入出庫や移動を待たせる。
        $inventories = DB::table('t_inventories')->where('id', $original->inventory_id);
        $inventory = $inventories->lockForUpdate()->first(['location_id', 'quantity', 'version']);

        // 画面を見ていた間に在庫が変わっていれば、古い内容で訂正を確定しない。
        if ((int) $inventory->version !== $payload['expected_version']) {
            return $this->error('VERSION_CONFLICT', '在庫が更新されました。最新の在庫を確認してください。', 409);
        }

        // 元の入庫100個と前回の訂正−90個で有効な入庫は10個。12個に直すなら今回は＋2個。
        $previousCorrections = DB::table('t_inventory_transactions')
            ->where('original_transaction_id', $original->id)
            ->sum('quantity_change');
        $effectiveQuantity = $original->quantity_change + $previousCorrections;
        $difference = $payload['corrected_quantity'] - $effectiveQuantity;

        if ($difference === 0) {
            return $this->error('NO_QUANTITY_CHANGE', '訂正前と訂正後の入庫数量が同じです。', 422);
        }

        // すでに出庫した分もあるので、棚の在庫には訂正の差分だけを足す。
        $before = (int) $inventory->quantity;
        $after = $before + $difference;
        if ($after < 0) {
            return $this->error('INSUFFICIENT_STOCK', '訂正すると棚の在庫がマイナスになります。', 409);
        }
        if ($after > self::MAX_QUANTITY) {
            return $this->error('QUANTITY_LIMIT_EXCEEDED', '訂正後の数量が在庫数の上限を超えます。', 409);
        }

        $inventories->update([
            'quantity' => $after,
            'version' => $inventory->version + 1,
            'updated_at' => $now,
        ]);

        // 元の入庫行は残す。新しい行を元の入庫IDにひも付け、いつ、いくつ訂正したかを記録する。
        $transactionId = DB::table('t_inventory_transactions')->insertGetId([
            'operation_id' => $operationId,
            'inventory_id' => $original->inventory_id,
            'original_transaction_id' => $original->id,
            'quantity_change' => $difference,
            'correction_reason' => $payload['correction_reason'],
            'created_at' => $now,
        ]);

        $locationCode = DB::table('m_locations')->where('id', $inventory->location_id)->value('location_code');

        return response()->json(['data' => [
            'operation_id' => $operationId,
            'status' => 'succeeded',
            'changes' => [[
                'transaction_id' => $transactionId,
                'location_code' => $locationCode,
                'before' => $before,
                'after' => $after,
            ]],
        ]]);
    }

    private function error(string $code, string $message, int $status): JsonResponse
    {
        return response()->json(['error' => ['code' => $code, 'message' => $message]], $status);
    }
}

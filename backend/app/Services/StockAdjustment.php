<?php

namespace App\Services;

use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Validator;

// 入庫と出庫で、操作IDの確認・現在庫の更新・履歴の保存を共通化する。
class StockAdjustment
{
    private const MAX_QUANTITY = 2147483647; // 現在庫と履歴の数量列はMySQLの符号付きINT。

    public function apply(Request $request, string $operationType): JsonResponse
    {
        $validator = Validator::make($request->all(), [
            'operation_id' => ['required', 'uuid'],
            'product_code' => ['required', 'string', 'max:20'],
            'location_code' => ['required', 'string', 'max:20'],
            'quantity' => ['required', 'integer', 'min:1', 'max:'.self::MAX_QUANTITY],
        ]);

        if ($validator->fails()) {
            return $this->error('INVALID_INPUT', $validator->errors()->first(), 422);
        }

        $input = $validator->validated();
        $operationId = strtolower($input['operation_id']);
        $userId = $request->user()->id;
        $payload = [
            'location_code' => $input['location_code'],
            'product_code' => $input['product_code'],
            'quantity' => (int) $input['quantity'],
        ];

        // 途中で例外が起きたら全体を取り消す。行ロックが競合したらトランザクションを再試行する。
        return DB::transaction(function () use ($operationId, $userId, $payload, $operationType) {
            $now = now();
            $operations = DB::table('t_inventory_operations');

            // 同じ操作IDの行がすでにあればその行を使い、保存済みの入力や結果を上書きしない。
            $operations->upsert([
                'id' => $operationId,
                'user_id' => $userId,
                'operation_type' => $operationType,
                'request_data' => json_encode($payload, JSON_THROW_ON_ERROR),
                'status' => 'pending',
                'created_at' => $now,
            ], ['id'], ['id']);

            $operation = $operations->where('id', $operationId)->lockForUpdate()->first();
            if ((int) $operation->user_id !== (int) $userId) {
                return $this->error('OPERATION_FORBIDDEN', '他の作業者の操作IDです。', 403);
            }

            $savedRequest = json_decode($operation->request_data, true, flags: JSON_THROW_ON_ERROR);
            ksort($savedRequest); // MySQLがJSON内のキーを並べ替えても、値を厳密に比較できるようにする。
            if ($operation->operation_type !== $operationType || $savedRequest !== $payload) {
                return $this->error('OPERATION_CONFLICT', '同じ操作IDに別の操作内容が登録されています。', 409);
            }

            if ($operation->status !== 'pending') {
                $savedResult = json_decode($operation->result_data, true, flags: JSON_THROW_ON_ERROR);

                return response()->json($savedResult['body'], $savedResult['http_status']);
            }

            $result = $this->changeStock($operationId, $payload, $now, $operationType === 'in');
            $operations->update([
                'status' => $result->isSuccessful() ? 'succeeded' : 'rejected',
                'result_data' => json_encode([
                    'http_status' => $result->getStatusCode(),
                    'body' => $result->getData(true),
                ], JSON_THROW_ON_ERROR),
                'completed_at' => $now,
            ]);

            return $result;
        }, attempts: 3);
    }

    private function changeStock(string $operationId, array $payload, \DateTimeInterface $now, bool $receiving): JsonResponse
    {
        // 確定処理が終わるまで商品と棚を保持する。
        $product = DB::table('m_products')->where('product_code', $payload['product_code'])->sharedLock()->first();
        if ($product === null) {
            return $this->error('PRODUCT_NOT_FOUND', '商品が見つかりません。', 404);
        }
        if ($receiving && ! $product->is_enabled) {
            return $this->error('PRODUCT_DISABLED', '使用停止中の商品は入庫できません。', 409);
        }

        $location = DB::table('m_locations')->where('location_code', $payload['location_code'])->sharedLock()->first();
        if ($location === null) {
            return $this->error('LOCATION_NOT_FOUND', '棚が見つかりません。', 404);
        }

        $stockKey = ['product_id' => $product->id, 'location_id' => $location->id];
        $inventories = DB::table('t_inventories');
        if ($receiving) {
            // 入庫の初回は在庫0の行を用意する。出庫に使える在庫行がなければ残数は0とする。
            $inventories->upsert($stockKey + [
                'created_at' => $now,
                'updated_at' => $now,
            ], ['product_id', 'location_id'], ['product_id']);
        }

        // 同じ棚からの出庫が重なった場合、後の処理はここで待ち、確定後の数量を読む。
        $inventory = $inventories->where($stockKey)->lockForUpdate()->first();
        $before = (int) ($inventory->quantity ?? 0);
        $change = $receiving ? $payload['quantity'] : -$payload['quantity'];
        $after = $before + $change;
        if ($after < 0) {
            return $this->error('INSUFFICIENT_STOCK', "在庫が不足しています。棚の残りは{$before}個です。", 409);
        }
        if ($after > self::MAX_QUANTITY) {
            return $this->error('QUANTITY_LIMIT_EXCEEDED', '入庫後の数量が在庫数の上限を超えます。', 409);
        }

        $inventories->update([
            'quantity' => $after,
            'version' => $inventory->version + 1,
            'updated_at' => $now,
        ]);

        $transactionId = DB::table('t_inventory_transactions')->insertGetId([
            'operation_id' => $operationId,
            'inventory_id' => $inventory->id,
            'quantity_change' => $change,
            'created_at' => $now,
        ]);

        return response()->json(['data' => [
            'operation_id' => $operationId,
            'status' => 'succeeded',
            'changes' => [[
                'transaction_id' => $transactionId,
                'location_code' => $location->location_code,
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

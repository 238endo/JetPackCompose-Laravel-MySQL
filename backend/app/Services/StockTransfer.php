<?php

namespace App\Services;

use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Validator;

// 在庫移動。移動元と移動先の更新、履歴2件、操作結果を一括で確定する。
class StockTransfer
{
    private const MAX_QUANTITY = 2147483647;

    public function apply(Request $request): JsonResponse
    {
        $validator = Validator::make($request->all(), [
            'operation_id' => ['required', 'uuid'],
            'product_code' => ['required', 'string', 'max:20'],
            'from_location_code' => ['required', 'string', 'max:20'],
            'to_location_code' => ['required', 'string', 'max:20', 'different:from_location_code'],
            'quantity' => ['required', 'integer', 'min:1', 'max:'.self::MAX_QUANTITY],
        ]);

        if ($validator->fails()) {
            return $this->error('INVALID_INPUT', $validator->errors()->first(), 422);
        }

        $input = $validator->validated();
        $operationId = strtolower($input['operation_id']);
        $userId = $request->user()->id;
        // 再送の比較に使うので、キーはアルファベット順に並べる。
        $payload = [
            'from_location_code' => $input['from_location_code'],
            'product_code' => $input['product_code'],
            'quantity' => (int) $input['quantity'],
            'to_location_code' => $input['to_location_code'],
        ];

        return DB::transaction(function () use ($operationId, $userId, $payload) {
            $now = now();
            $operations = DB::table('t_inventory_operations');

            $operations->upsert([
                'id' => $operationId,
                'user_id' => $userId,
                'operation_type' => 'move',
                'request_data' => json_encode($payload, JSON_THROW_ON_ERROR),
                'status' => 'pending',
                'created_at' => $now,
            ], ['id'], ['id']);

            $operation = $operations->where('id', $operationId)->lockForUpdate()->first();
            if ((int) $operation->user_id !== (int) $userId) {
                return $this->error('OPERATION_FORBIDDEN', '他の作業者の操作IDです。', 403);
            }

            $savedRequest = json_decode($operation->request_data, true, flags: JSON_THROW_ON_ERROR);
            ksort($savedRequest);
            if ($operation->operation_type !== 'move' || $savedRequest !== $payload) {
                return $this->error('OPERATION_CONFLICT', '同じ操作IDに別の操作内容が登録されています。', 409);
            }

            // 処理済みの操作IDなら、在庫を動かさず保存した結果を返す。
            if ($operation->status !== 'pending') {
                $savedResult = json_decode($operation->result_data, true, flags: JSON_THROW_ON_ERROR);

                return response()->json($savedResult['body'], $savedResult['http_status']);
            }

            $result = $this->move($operationId, $payload, $now);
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

    private function move(string $operationId, array $payload, \DateTimeInterface $now): JsonResponse
    {
        // 使用停止の商品も、残っている在庫は移動できる。
        $product = DB::table('m_products')->where('product_code', $payload['product_code'])->sharedLock()->first();
        if ($product === null) {
            return $this->error('PRODUCT_NOT_FOUND', '商品が見つかりません。', 404);
        }

        $from = DB::table('m_locations')->where('location_code', $payload['from_location_code'])->sharedLock()->first();
        $to = DB::table('m_locations')->where('location_code', $payload['to_location_code'])->sharedLock()->first();
        if ($from === null || $to === null) {
            return $this->error('LOCATION_NOT_FOUND', '棚が見つかりません。', 404);
        }
        // コードの大文字・小文字違いなどで、同じ棚を指していないか確認する。
        if ($from->id === $to->id) {
            return $this->error('INVALID_INPUT', '移動元と移動先には別の棚を指定してください。', 422);
        }

        // 移動の向きに関係なく棚IDの小さい順にロックし、逆向きの移動とのデッドロックを防ぐ。
        $locationIds = [$from->id, $to->id];
        sort($locationIds);

        $inventories = [];
        foreach ($locationIds as $locationId) {
            $stockKey = ['product_id' => $product->id, 'location_id' => $locationId];
            // 在庫の行がない棚には、数量0の行を用意する。
            DB::table('t_inventories')->upsert($stockKey + [
                'created_at' => $now,
                'updated_at' => $now,
            ], ['product_id', 'location_id'], ['product_id']);
            $inventories[$locationId] = DB::table('t_inventories')->where($stockKey)->lockForUpdate()->first();
        }

        $quantity = $payload['quantity'];
        $available = (int) $inventories[$from->id]->quantity;
        if ($available < $quantity) {
            return $this->error('INSUFFICIENT_STOCK', "在庫が不足しています。移動元の残りは{$available}個です。", 409);
        }
        if ((int) $inventories[$to->id]->quantity + $quantity > self::MAX_QUANTITY) {
            return $this->error('QUANTITY_LIMIT_EXCEEDED', '移動後の数量が在庫数の上限を超えます。', 409);
        }

        // 応答と履歴は、移動元・移動先の順にする。
        $changes = [];
        foreach ([[$from, -$quantity], [$to, $quantity]] as [$location, $change]) {
            $inventory = $inventories[$location->id];
            $before = (int) $inventory->quantity;

            DB::table('t_inventories')->where('id', $inventory->id)->update([
                'quantity' => $before + $change,
                'version' => $inventory->version + 1,
                'updated_at' => $now,
            ]);

            $transactionId = DB::table('t_inventory_transactions')->insertGetId([
                'operation_id' => $operationId,
                'inventory_id' => $inventory->id,
                'quantity_change' => $change,
                'created_at' => $now,
            ]);

            $changes[] = [
                'transaction_id' => $transactionId,
                'location_code' => $location->location_code,
                'before' => $before,
                'after' => $before + $change,
            ];
        }

        return response()->json(['data' => [
            'operation_id' => $operationId,
            'status' => 'succeeded',
            'changes' => $changes,
        ]]);
    }

    private function error(string $code, string $message, int $status): JsonResponse
    {
        return response()->json(['error' => ['code' => $code, 'message' => $message]], $status);
    }
}
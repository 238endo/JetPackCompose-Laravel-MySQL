<?php

namespace App\Services;

use Illuminate\Http\JsonResponse;
use Illuminate\Support\Facades\DB;

// 在庫操作のID確保・再送判定・結果保存を、在庫の変更と同じトランザクションで行う。
class InventoryOperation
{
    public function run(string $operationId, int $userId, string $operationType, array $payload, callable $apply): JsonResponse
    {
        $operationId = strtolower($operationId);
        ksort($payload);

        return DB::transaction(function () use ($operationId, $userId, $operationType, $payload, $apply) {
            $now = now();
            $operations = DB::table('t_inventory_operations');

            // IDが未登録なら確保する。すでにあればID以外の内容は書き換えない。
            $operations->upsert([
                'id' => $operationId,
                'user_id' => $userId,
                'operation_type' => $operationType,
                'request_data' => json_encode($payload, JSON_THROW_ON_ERROR),
                'status' => 'pending',
                'created_at' => $now,
            ], ['id'], ['id']);

            $operation = $operations->where('id', $operationId)->lockForUpdate()->first();
            if ((int) $operation->user_id !== $userId) {
                return $this->error('OPERATION_FORBIDDEN', '他の作業者の操作IDです。', 403);
            }

            $savedRequest = json_decode($operation->request_data, true, flags: JSON_THROW_ON_ERROR);
            ksort($savedRequest); // MySQLがJSONのキーを並べ替えても、同じ内容なら一致する。
            if ($operation->operation_type !== $operationType || $savedRequest !== $payload) {
                return $this->error('OPERATION_CONFLICT', '同じ操作IDに別の操作内容が登録されています。', 409);
            }

            // 再送はここで返す。前回の成功で増えたversionを、改めてチェックする必要はない。
            if ($operation->status !== 'pending') {
                $saved = json_decode($operation->result_data, true, flags: JSON_THROW_ON_ERROR);

                return response()->json($saved['body'], $saved['http_status']);
            }

            // 初回だけ、呼び出し元から渡された在庫変更を実行する。例外なら操作IDの登録も取り消される。
            $result = $apply($operationId, $now);
            $operations->update([
                'status' => $result->isSuccessful() ? 'succeeded' : 'rejected',
                'result_data' => json_encode([
                    'http_status' => $result->getStatusCode(),
                    'body' => $result->getData(true),
                ], JSON_THROW_ON_ERROR),
                'completed_at' => now(),
            ]);

            return $result;
        }, attempts: 3);
    }

    private function error(string $code, string $message, int $status): JsonResponse
    {
        return response()->json(['error' => ['code' => $code, 'message' => $message]], $status);
    }
}

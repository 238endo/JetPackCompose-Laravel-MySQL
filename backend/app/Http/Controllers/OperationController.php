<?php

namespace App\Http\Controllers;

use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

// 通信が切れたときに、操作IDで保存済みの結果を確認する（API011）。在庫は変更しない。
class OperationController extends Controller
{
    public function show(Request $request, string $operationId): JsonResponse
    {
        $operation = DB::table('t_inventory_operations')->where('id', strtolower($operationId))->first();

        // 未登録、または処理がまだ確定していない操作は「結果なし」とする。
        if ($operation === null || $operation->status === 'pending') {
            return $this->error('OPERATION_NOT_FOUND', '操作の結果はまだ登録されていません。', 404);
        }
        if ((int) $operation->user_id !== (int) $request->user()->id) {
            return $this->error('OPERATION_FORBIDDEN', '他の作業者の操作IDです。', 403);
        }

        $saved = json_decode($operation->result_data, true, flags: JSON_THROW_ON_ERROR);

        return response()->json($saved['body'], $saved['http_status']);
    }

    private function error(string $code, string $message, int $status): JsonResponse
    {
        return response()->json(['error' => ['code' => $code, 'message' => $message]], $status);
    }
}
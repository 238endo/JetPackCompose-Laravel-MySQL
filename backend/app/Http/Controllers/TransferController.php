<?php

namespace App\Http\Controllers;

use App\Services\StockTransfer;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

// 在庫移動用URLを受け付け、移動処理を呼ぶ。
class TransferController extends Controller
{
    public function store(Request $request, StockTransfer $transfer): JsonResponse
    {
        return $transfer->apply($request);
    }
}

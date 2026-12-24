<?php

namespace App\Http\Controllers;

use App\Services\StockAdjustment;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

// 入庫用URLを受け付け、共通の在庫更新処理を「入庫」として呼ぶ。
class ReceivingController extends Controller
{
    public function store(Request $request, StockAdjustment $stock): JsonResponse
    {
        return $stock->apply($request, 'in');
    }
}

<?php

namespace App\Http\Controllers;

use App\Services\StockAdjustment;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

// 出庫用URLを受け付け、共通の在庫更新処理を「出庫」として呼ぶ。
class ShippingController extends Controller
{
    public function store(Request $request, StockAdjustment $stock): JsonResponse
    {
        return $stock->apply($request, 'out');
    }
}

<?php

namespace App\Http\Controllers;

use App\Models\Product;
use Illuminate\Http\Request;

class ProductController extends Controller
{
    public function index()
    {
        // 商品コード順に並べ、一覧で返す列を指定して取得する
        $products = Product::orderBy('product_code')
            ->get(['id', 'product_code', 'product_name', 'barcode', 'is_enabled']);

        return response()->json(['data' => $products]);
    }
}

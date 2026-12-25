<?php

namespace App\Http\Controllers;

use App\Models\Product;
use Illuminate\Http\Request;

class ProductController extends Controller
{
    public function index(Request $request)
    {
        // barcode を指定した場合は完全一致で絞り込む。指定がなければ全件を返す。
        $filters = $request->validate(['barcode' => ['sometimes', 'required', 'string', 'max:20']]);

        // 商品コード順に並べ、一覧で返す列を指定して取得する
        $products = Product::orderBy('product_code')
            ->when(isset($filters['barcode']), fn ($query) => $query->where('barcode', $filters['barcode']))
            ->get(['id', 'product_code', 'product_name', 'barcode', 'is_enabled']);

        return response()->json(['data' => $products]);
    }
}

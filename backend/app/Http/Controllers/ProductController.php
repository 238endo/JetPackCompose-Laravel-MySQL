<?php

namespace App\Http\Controllers;

use App\Http\Requests\StoreProductRequest;
use App\Models\Product;
use Illuminate\Database\UniqueConstraintViolationException;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Validation\ValidationException;

class ProductController extends Controller
{
    private const LIST_COLUMNS = ['id', 'product_code', 'product_name', 'barcode', 'is_enabled'];

    public function index(Request $request): JsonResponse
    {
        $filters = $request->validate([
            'barcode' => ['sometimes', 'required', 'string', 'max:20', 'prohibits:product_code,q'],
            'product_code' => ['sometimes', 'required', 'string', 'max:20', 'prohibits:q'],
            'q' => ['sometimes', 'required', 'string', 'max:255'],
        ]);

        // 作業者の業務用照会は完全一致。マスタ一覧と部分一致検索は管理者に限定する。
        abort_unless(isset($filters['barcode']) || isset($filters['product_code'])
            || $request->user()->role === 'admin', 403, '管理者権限が必要です。');

        $query = Product::query()->orderBy('product_code');
        foreach (['barcode', 'product_code'] as $field) {
            if (isset($filters[$field])) {
                $query->where($field, $filters[$field]);
            }
        }
        if (isset($filters['q'])) {
            // 利用者が入力した % と _ は検索用の記号ではなく文字として扱う。
            $pattern = '%'.addcslashes($filters['q'], '\\%_').'%';
            $query->where(fn ($query) => $query->where('product_code', 'like', $pattern)
                ->orWhere('product_name', 'like', $pattern));
        }

        return response()->json(['data' => $query->get(self::LIST_COLUMNS)]);
    }

    public function store(StoreProductRequest $request): JsonResponse
    {
        $input = $request->validated();
        $product = new Product;
        $product->product_code = $input['product_code'];
        $product->product_name = $input['product_name'];
        $product->barcode = $input['barcode'];
        $product->is_enabled = 1;

        try {
            $product->save();
        } catch (UniqueConstraintViolationException $error) {
            // 入力チェックの後に別の登録が先に確定した場合は、MySQLが重複を止める。
            // 制約名から商品コードとバーコードを区別し、入力チェックと同じメッセージを返す。
            $detail = $error->errorInfo[2] ?? '';
            if (! preg_match("/for key '(?:m_products\.)?m_products_(product_code|barcode)_unique'$/", $detail, $matches)) {
                throw $error;
            }

            $field = $matches[1];

            throw ValidationException::withMessages([$field => $request->messages()["{$field}.unique"]]);
        }

        return response()->json(['data' => $product->only(self::LIST_COLUMNS)], 201);
    }

    public function update(Request $request, string $id): JsonResponse
    {
        if ($request->user()->role !== 'admin') {
            return response()->json([
                'error' => ['code' => 'ADMIN_REQUIRED', 'message' => '管理者権限が必要です。'],
            ], 403);
        }

        $input = $request->validate([
            'product_name' => ['required_without:is_enabled', 'string', 'max:255'],
            'is_enabled' => ['required_without:product_name', 'boolean'],
        ]);
        $product = Product::query()->findOrFail($id, self::LIST_COLUMNS);

        // PATCHでは送られた項目だけを更新し、商品IDと在庫・履歴のつながりを保つ。
        if (array_key_exists('product_name', $input)) {
            $product->product_name = $input['product_name'];
        }
        if (array_key_exists('is_enabled', $input)) {
            // falseも使用停止を指示する値なので、値の真偽ではなくキーの有無を見る。
            $product->is_enabled = (int) $input['is_enabled'];
        }
        $product->save();

        return response()->json(['data' => $product->only(self::LIST_COLUMNS)]);
    }
}

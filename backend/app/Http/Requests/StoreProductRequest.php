<?php

namespace App\Http\Requests;

use Illuminate\Foundation\Http\FormRequest;
use Illuminate\Validation\Rule;

// 商品登録を許可する利用者と、商品コード・バーコードなどの入力を確認する。
class StoreProductRequest extends FormRequest
{
    public function authorize(): bool
    {
        return $this->user()?->role === 'admin';
    }

    public function rules(): array
    {
        return [
            // 入力したコードが商品マスタに登録済みなら、登録処理に進む前に止める。
            'product_code' => ['required', 'string', 'max:20', Rule::unique('m_products', 'product_code')],
            'product_name' => ['required', 'string', 'max:255'],
            'barcode' => ['required', 'string', 'max:20', Rule::unique('m_products', 'barcode')],
        ];
    }

    public function messages(): array
    {
        return [
            'product_code.unique' => 'この商品コードはすでに登録されています。',
            'barcode.unique' => 'このバーコードはすでに登録されています。',
        ];
    }
}

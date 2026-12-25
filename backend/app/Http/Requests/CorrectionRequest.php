<?php

namespace App\Http\Requests;

use Illuminate\Auth\Access\Response;
use Illuminate\Foundation\Http\FormRequest;

// 入庫数量訂正（API016）の「誰が送れるか」と「何を送れるか」をまとめる。
// コントローラーの引数に指定すると、store() が呼ばれる前に authorize() → rules() の順で確認される。
class CorrectionRequest extends FormRequest
{
    /* C#では、こんな感じで書く
    public class CorrectionRequest
    {
        // DBに存在するかのチェックは属性にないので、自分で書く
        public long? original_transaction_id { get; set; }

        [Required, Range(0, int.MaxValue)]
        public int? corrected_quantity { get; set; }

        [Required, StringLength(255)]
        public string correction_reason { get; set; }

        [Required, Range(0, int.MaxValue)]
        public int? expected_version { get; set; }
    }
    */

    // 権限の確認。拒否すると 403 になる。
    public function authorize(): Response
    {
        return $this->user()->role === 'admin'
            ? Response::allow()
            : Response::deny('管理者権限が必要です。');
    }

    // 入力チェック。失敗すると 422 になる。
    public function rules(): array
    {
        return [
            // 元の取引ID。t_inventory_transactions の id 列に、その値があるかを確認する。
            'original_transaction_id' => 'required|integer|exists:t_inventory_transactions,id',
            'corrected_quantity' => 'required|integer|min:0',
            'correction_reason' => 'required|string|max:255',
            'expected_version' => 'required|integer|min:0',
        ];
    }
}
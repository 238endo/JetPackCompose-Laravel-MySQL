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
        [Required]
        public Guid? operation_id { get; set; }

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
            // 通信が切れて再送するときも、初回と同じ操作IDを送る。
            'operation_id' => 'required|uuid',
            // 元の取引ID。t_inventory_transactions の id 列に、その値があるかを確認する。
            'original_transaction_id' => 'required|integer|exists:t_inventory_transactions,id',
            // 現在庫と履歴の数量列に収まる整数を受け取る。
            'corrected_quantity' => 'required|integer|min:0|max:2147483647',
            'correction_reason' => 'required|string|max:255',
            'expected_version' => 'required|integer|min:0',
        ];
    }
}

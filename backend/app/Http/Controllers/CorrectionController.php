<?php

namespace App\Http\Controllers;

use App\Http\Requests\CorrectionRequest;

class CorrectionController extends Controller
{
    // 権限と入力の確認は CorrectionRequest が済ませてから、ここに来る。
    public function store(CorrectionRequest $request)
    {
        // チェックに通った4項目だけが入る。
        $validated = $request->validated();

        // 訂正処理は次の課題。今は「未実装」を返す。
        return response()->json([], 501);
    }
}

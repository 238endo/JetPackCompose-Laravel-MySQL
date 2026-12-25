<?php

namespace Tests\Feature;

use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class CorrectionTest extends TestCase
{
    use RefreshDatabase;

    public function test_worker_cannot_correct(): void
    {
        // ★重要
        // 1. factory()->create(): testing DBの users テーブルに作業者を1行登録する（指定しない項目は自動で埋まる）。
        // 2. Sanctum::actingAs(): このテスト内の通信を「そのユーザーがログイン済み」として扱わせる。
        // 3. テストは「クライアントのふりをしてリクエストを送る」だけなので、
        //    認証なしで送れば、ログインしていない人からのアクセスとして扱われます。
        // ログインAPIもトークンも不要。サーバー側は $request->user() でこのユーザーを参照する。
        Sanctum::actingAs(User::factory()->create(['login_id' => 'worker', 'role' => 'worker']));

        // TODO: POST /api/corrections を呼び、権限なしの応答を確認する
        // ログインAPIをここで叩けってこと？
      $response = $this->postJson('/api/corrections', [
            'original_transaction_id' => 1,
            'corrected_quantity' => 10,
            'correction_reason' => '数え間違い',
            'expected_version' => 1,
        ]);
        $response->assertForbidden();
    }

    // TODO: 未ログインの場合のテスト

    public function test_noLogin_cannot_correct(): void
    {
        $response = $this->postJson('/api/corrections', [
            'original_transaction_id' => 1,
            'corrected_quantity' => 10,
            'correction_reason' => '数え間違い',
            'expected_version' => 1,
        ]);
        $response->assertUnauthorized();
    }


    // TODO: 管理者が空の入力を送った場合のテスト（権限は通り、入力チェックで止まる）
    public function test_admin_enter_empty_input(): void
    {
        // ログイン済みの管理者ユーザーを作成
        Sanctum::actingAs(User::factory()->create(['login_id' => 'admin', 'role' => 'admin']));

        $response = $this->postJson('/api/corrections', []);
        $response->	assertUnprocessable();
    }


}
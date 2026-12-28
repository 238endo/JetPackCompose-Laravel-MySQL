<?php

namespace Tests\Feature;

use App\Models\User;
use Database\Seeders\LocationSeeder;
use Database\Seeders\ProductSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;
use Laravel\Sanctum\Sanctum;
use RuntimeException;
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

    public function test_correction_appends_the_difference_and_replays_a_saved_result(): void
    {
        $correction = $this->prepareReceipt();
        $originalId = $correction['original_transaction_id'];

        // 100個を10個に訂正すると、元の行は残り、差分−90の行が増える。
        $first = $this->postJson('/api/corrections', $correction)->assertOk()
            ->assertJsonPath('data.changes.0.before', 100)
            ->assertJsonPath('data.changes.0.after', 10);
        $firstId = $first->json('data.changes.0.transaction_id');
        $this->assertDatabaseHas('t_inventory_transactions', [
            'id' => $firstId,
            'original_transaction_id' => $originalId,
            'quantity_change' => -90,
            'correction_reason' => $correction['correction_reason'],
        ]);

        // versionが進んでも、同じ操作IDを送れば保存した応答を返す。
        $this->postJson('/api/corrections', $correction)->assertOk()->assertExactJson($first->json());
        $this->getJson('/api/operations/'.$correction['operation_id'])->assertOk()->assertExactJson($first->json());
        $this->postJson('/api/corrections', array_replace($correction, ['corrected_quantity' => 12]))
            ->assertConflict()->assertJsonPath('error.code', 'OPERATION_CONFLICT');

        // 12個への再訂正も同じ元の入庫を指定し、前回の訂正後の10個との差分を残す。
        $second = $this->postJson('/api/corrections', array_replace($correction, [
            'operation_id' => (string) Str::uuid(),
            'corrected_quantity' => 12,
            'expected_version' => 2,
        ]))->assertOk()->assertJsonPath('data.changes.0.after', 12);
        $secondId = $second->json('data.changes.0.transaction_id');

        $this->assertDatabaseHas('t_inventories', ['quantity' => 12, 'version' => 3]);
        $this->assertDatabaseHas('t_inventory_transactions', ['id' => $originalId, 'quantity_change' => 100]);
        $this->assertDatabaseHas('t_inventory_transactions', [
            'id' => $secondId, 'original_transaction_id' => $originalId, 'quantity_change' => 2,
        ]);
        $this->assertDatabaseCount('t_inventory_transactions', 3);
        $this->assertDatabaseHas('t_inventory_operations', ['id' => $correction['operation_id'], 'status' => 'succeeded']);
        $this->getJson('/api/transactions/'.$originalId)->assertOk()
            ->assertJsonPath('data.effective_quantity', 12)
            ->assertJsonPath('data.related_transaction_ids', [$firstId, $secondId]);
    }

    public function test_correction_checks_version_stock_quantity_and_original_type(): void
    {
        $correction = $this->prepareReceipt();
        $shipped = $this->postJson('/api/shippings', [
            'operation_id' => (string) Str::uuid(), 'product_code' => 'P001', 'location_code' => 'A-01', 'quantity' => 20,
        ])->assertOk();

        $this->postJson('/api/corrections', $correction)
            ->assertConflict()->assertJsonPath('error.code', 'VERSION_CONFLICT');

        $negative = array_replace($correction, ['operation_id' => (string) Str::uuid(), 'expected_version' => 2]);
        $rejected = $this->postJson('/api/corrections', $negative)
            ->assertConflict()->assertJsonPath('error.code', 'INSUFFICIENT_STOCK');
        $this->postJson('/api/corrections', $negative)->assertConflict()->assertExactJson($rejected->json());

        $this->postJson('/api/corrections', array_replace($negative, [
            'operation_id' => (string) Str::uuid(), 'corrected_quantity' => 100,
        ]))->assertUnprocessable()->assertJsonPath('error.code', 'NO_QUANTITY_CHANGE');

        $this->postJson('/api/corrections', array_replace($negative, [
            'operation_id' => (string) Str::uuid(),
            'original_transaction_id' => $shipped->json('data.changes.0.transaction_id'),
        ]))->assertUnprocessable()->assertJsonPath('error.code', 'INVALID_CORRECTION_TARGET');

        $this->assertDatabaseHas('t_inventories', ['quantity' => 80, 'version' => 2]);
        $this->assertDatabaseHas('t_inventory_operations', ['id' => $negative['operation_id'], 'status' => 'rejected']);
        $this->assertDatabaseCount('t_inventory_transactions', 2);
    }

    public function test_correction_rolls_back_if_writing_the_history_fails(): void
    {
        $correction = $this->prepareReceipt();

        // 現在庫を書き換えた後の履歴INSERTを失敗させ、３つの保存をまとめて取り消せるか見る。
        DB::connection()->beforeExecuting(function (string $sql) {
            if (str_starts_with($sql, 'insert into `t_inventory_transactions`')) {
                throw new RuntimeException('Simulated correction history error');
            }
        });

        $this->postJson('/api/corrections', $correction)->assertInternalServerError();
        $this->assertDatabaseHas('t_inventories', ['quantity' => 100, 'version' => 1]);
        $this->assertDatabaseCount('t_inventory_transactions', 1);
        $this->assertDatabaseMissing('t_inventory_operations', ['id' => $correction['operation_id']]);
    }

    private function prepareReceipt(): array
    {
        $this->seed([ProductSeeder::class, LocationSeeder::class]);
        Sanctum::actingAs(User::factory()->create(['login_id' => 'correction-admin-test', 'role' => 'admin']));

        $receipt = $this->postJson('/api/receivings', [
            'operation_id' => (string) Str::uuid(), 'product_code' => 'P001', 'location_code' => 'A-01', 'quantity' => 100,
        ])->assertOk();

        return [
            'operation_id' => (string) Str::uuid(),
            'original_transaction_id' => $receipt->json('data.changes.0.transaction_id'),
            'corrected_quantity' => 10,
            'correction_reason' => '数量の数え間違い',
            'expected_version' => 1,
        ];
    }
}

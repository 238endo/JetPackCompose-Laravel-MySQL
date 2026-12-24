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

// 入庫の確定・再送・ロールバックを、実際のMySQLテーブルに対して検証する。
class ReceivingTest extends TestCase
{
    use RefreshDatabase;

    public function test_it_receives_stock_once_for_the_same_operation_id(): void
    {
        $payload = $this->prepareReceiving();

        $first = $this->postJson('/api/receivings', $payload)
            ->assertOk()
            ->assertJsonPath('data.changes.0.before', 0)
            ->assertJsonPath('data.changes.0.after', 30);

        $this->postJson('/api/receivings', $payload)->assertOk()->assertExactJson($first->json());
        $this->postJson('/api/receivings', array_replace($payload, ['quantity' => 31]))->assertConflict();

        Sanctum::actingAs(User::factory()->create(['login_id' => 'receiving-other-worker']));
        $this->postJson('/api/receivings', $payload)->assertForbidden();

        $this->assertDatabaseHas('t_inventories', ['quantity' => 30, 'version' => 1]);
        $this->assertDatabaseHas('t_inventory_transactions', ['operation_id' => $payload['operation_id'], 'quantity_change' => 30]);
        $this->assertDatabaseHas('t_inventory_operations', ['id' => $payload['operation_id'], 'status' => 'succeeded']);
        $this->assertDatabaseCount('t_inventory_transactions', 1);
    }

    public function test_a_history_write_failure_rolls_back_stock_and_the_operation(): void
    {
        $payload = $this->prepareReceiving();
        $this->postJson('/api/receivings', $payload)->assertOk();

        // 現在庫の更新直後、履歴のINSERTだけを失敗させる。
        DB::connection()->beforeExecuting(function (string $query) {
            if (str_starts_with($query, 'insert into `t_inventory_transactions`')) {
                throw new RuntimeException('Simulated history write failure');
            }
        });

        $failed = array_replace($payload, ['operation_id' => (string) Str::uuid()]);
        $this->postJson('/api/receivings', $failed)->assertInternalServerError();

        $this->assertDatabaseHas('t_inventories', ['quantity' => 30, 'version' => 1]);
        $this->assertDatabaseCount('t_inventory_transactions', 1);
        $this->assertDatabaseMissing('t_inventory_operations', ['id' => $failed['operation_id']]);
    }

    public function test_invalid_quantities_are_rejected_and_disabled_product_results_are_saved(): void
    {
        $payload = $this->prepareReceiving();
        $this->postJson('/api/receivings', array_replace($payload, ['quantity' => 0]))->assertUnprocessable();
        $this->assertDatabaseEmpty('t_inventory_operations');

        DB::table('m_products')->where('product_code', $payload['product_code'])->update(['is_enabled' => false]);
        $rejected = $this->postJson('/api/receivings', $payload)->assertConflict();
        $this->postJson('/api/receivings', $payload)->assertConflict()->assertExactJson($rejected->json());

        $this->assertDatabaseHas('t_inventory_operations', ['id' => $payload['operation_id'], 'status' => 'rejected']);
        $this->assertDatabaseEmpty('t_inventories');
        $this->assertDatabaseEmpty('t_inventory_transactions');
    }

    private function prepareReceiving(): array
    {
        $this->seed([ProductSeeder::class, LocationSeeder::class]);
        Sanctum::actingAs(User::factory()->create(['login_id' => 'receiving-worker']));

        return [
            'operation_id' => (string) Str::uuid(),
            'product_code' => 'P001',
            'location_code' => 'A-01',
            'quantity' => 30,
        ];
    }
}

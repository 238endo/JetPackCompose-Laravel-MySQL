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

// 在庫移動で、2つの棚がセットで更新されることを確認する。
class TransferTest extends TestCase
{
    use RefreshDatabase;

    protected function setUp(): void
    {
        parent::setUp();

        $this->seed([ProductSeeder::class, LocationSeeder::class]);
        Sanctum::actingAs(User::factory()->create(['login_id' => 'transfer-worker']));

        // 開始状態: A-01 に30個、A-02 に10個。
        foreach (['A-01' => 30, 'A-02' => 10] as $location => $quantity) {
            $this->postJson('/api/receivings', [
                'operation_id' => (string) Str::uuid(),
                'product_code' => 'P001',
                'location_code' => $location,
                'quantity' => $quantity,
            ])->assertOk();
        }
    }

    public function test_transfer_updates_both_locations_once(): void
    {
        $body = $this->body(5);

        $this->postJson('/api/transfers', $body)->assertOk()
            ->assertJsonPath('data.changes.0.after', 25)
            ->assertJsonPath('data.changes.1.after', 15);

        // 同じ操作IDで再送しても、二重に移動しない。
        $this->postJson('/api/transfers', $body)->assertOk();

        $this->assertStock(25, 15);
        $this->assertDatabaseCount('t_inventory_transactions', 4);
    }

    public function test_insufficient_stock_changes_nothing(): void
    {
        $this->postJson('/api/transfers', $this->body(31))->assertStatus(409);

        $this->assertStock(30, 10);
        $this->assertDatabaseCount('t_inventory_transactions', 2);
    }

    public function test_failure_in_the_middle_rolls_back_both_locations(): void
    {
        // 移動先（2件目）の履歴を書いた直後に、わざと失敗させる。
        $count = 0;
        DB::listen(function ($query) use (&$count) {
            if (str_starts_with($query->sql, 'insert into `t_inventory_transactions`') && ++$count === 2) {
                throw new RuntimeException('テスト用の失敗');
            }
        });

        $this->postJson('/api/transfers', $this->body(5))->assertStatus(500);

        $this->assertSame(2, $count);
        $this->assertStock(30, 10);
        $this->assertDatabaseCount('t_inventory_transactions', 2);
        $this->assertDatabaseCount('t_inventory_operations', 2);
    }

    private function body(int $quantity): array
    {
        return [
            'operation_id' => (string) Str::uuid(),
            'product_code' => 'P001',
            'from_location_code' => 'A-01',
            'to_location_code' => 'A-02',
            'quantity' => $quantity,
        ];
    }

    private function assertStock(int $from, int $to): void
    {
        $quantities = DB::table('t_inventories')
            ->join('m_locations', 'm_locations.id', '=', 't_inventories.location_id')
            ->orderBy('location_code')
            ->pluck('quantity')
            ->all();

        $this->assertSame([$from, $to], $quantities);
    }
}
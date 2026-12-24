<?php

namespace Tests\Feature;

use App\Models\User;
use Database\Seeders\LocationSeeder;
use Database\Seeders\ProductSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Str;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

// 操作IDで、保存済みの結果を本人だけが確認できることを確かめる。
class OperationTest extends TestCase
{
    use RefreshDatabase;

    protected function setUp(): void
    {
        parent::setUp();

        $this->seed([ProductSeeder::class, LocationSeeder::class]);
        Sanctum::actingAs(User::factory()->create(['login_id' => 'operation-worker']));
    }

    public function test_returns_saved_success_without_changing_stock(): void
    {
        $id = (string) Str::uuid();
        $sent = $this->receive($id)->assertOk();

        $this->getJson("/api/operations/{$id}")->assertOk()->assertExactJson($sent->json());

        $this->assertDatabaseHas('t_inventories', ['quantity' => 30]);
        $this->assertDatabaseCount('t_inventory_transactions', 1);
    }

    public function test_returns_saved_rejection_with_original_status(): void
    {
        $id = (string) Str::uuid();
        $this->postJson('/api/shippings', $this->body($id))->assertStatus(409);

        $this->getJson("/api/operations/{$id}")
            ->assertStatus(409)
            ->assertJsonPath('error.code', 'INSUFFICIENT_STOCK');
    }

    public function test_unknown_operation_is_not_found(): void
    {
        $this->getJson('/api/operations/'.Str::uuid())->assertNotFound();
    }

    public function test_other_worker_is_forbidden(): void
    {
        $id = (string) Str::uuid();
        $this->receive($id)->assertOk();

        Sanctum::actingAs(User::factory()->create(['login_id' => 'operation-other']));

        $this->getJson("/api/operations/{$id}")->assertForbidden();
    }

    private function receive(string $id)
    {
        return $this->postJson('/api/receivings', $this->body($id));
    }

    private function body(string $id): array
    {
        return ['operation_id' => $id, 'product_code' => 'P001', 'location_code' => 'A-01', 'quantity' => 30];
    }
}
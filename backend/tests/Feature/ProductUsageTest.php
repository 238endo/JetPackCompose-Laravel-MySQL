<?php

namespace Tests\Feature;

use App\Models\User;
use Database\Seeders\LocationSeeder;
use Database\Seeders\ProductSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

// 商品マスタで変更できる項目と、使用停止後も続けられる業務を確認する。
class ProductUsageTest extends TestCase
{
    use RefreshDatabase;

    public function test_only_administrators_can_change_product_usage(): void
    {
        $this->seed(ProductSeeder::class);
        $productId = DB::table('m_products')->where('product_code', 'P001')->value('id');
        $url = '/api/products/'.$productId;

        $this->patchJson($url, ['is_enabled' => false])->assertUnauthorized();
        Sanctum::actingAs(User::factory()->create(['login_id' => 'product-worker', 'role' => 'worker']));
        $this->patchJson($url, ['is_enabled' => false])->assertForbidden();
        $this->assertDatabaseHas('m_products', ['id' => $productId, 'is_enabled' => true]);
    }

    public function test_patch_updates_only_the_supplied_product_fields(): void
    {
        $this->seed(ProductSeeder::class);
        $productId = DB::table('m_products')->where('product_code', 'P001')->value('id');
        $url = '/api/products/'.$productId;
        Sanctum::actingAs(User::factory()->create(['login_id' => 'edit-admin', 'role' => 'admin']));

        $this->patchJson($url, ['product_name' => '天然水'])->assertOk()
            ->assertJsonPath('data.product_name', '天然水')
            ->assertJsonPath('data.is_enabled', 1);

        $this->patchJson($url, ['is_enabled' => false])->assertOk()
            ->assertJsonPath('data.product_name', '天然水')
            ->assertJsonPath('data.is_enabled', 0);

        $this->patchJson($url, [])->assertUnprocessable();
        $this->assertDatabaseHas('m_products', [
            'id' => $productId,
            'product_code' => 'P001',
            'product_name' => '天然水',
            'is_enabled' => false,
        ]);
    }

    public function test_disabled_products_keep_their_stock_and_history_but_cannot_be_received(): void
    {
        $this->seed([ProductSeeder::class, LocationSeeder::class]);
        $productId = DB::table('m_products')->where('product_code', 'P001')->value('id');
        $url = '/api/products/'.$productId;
        Sanctum::actingAs(User::factory()->create(['login_id' => 'product-admin', 'role' => 'admin']));
        $stock = ['product_code' => 'P001', 'location_code' => 'A-01'];

        $receipt = $this->postJson('/api/receivings', $stock + [
            'operation_id' => (string) Str::uuid(), 'quantity' => 30,
        ])->assertOk();
        $receiptId = $receipt->json('data.changes.0.transaction_id');

        $this->patchJson($url, ['is_enabled' => false])->assertOk()
            ->assertJsonPath('data.id', $productId)
            ->assertJsonPath('data.is_enabled', 0);
        $this->getJson('/api/products')->assertOk()
            ->assertJsonPath('data.0.id', $productId)
            ->assertJsonPath('data.0.is_enabled', 0);

        $receivingCodes = $this->getJson('/api/inventory-options?receivable=true')->assertOk()->json('data.products');
        $this->assertNotContains('P001', array_column($receivingCodes, 'code'));
        $lookupCodes = $this->getJson('/api/inventory-options')->assertOk()->json('data.products');
        $this->assertContains('P001', array_column($lookupCodes, 'code'));

        $this->assertDatabaseHas('t_inventories', ['product_id' => $productId, 'quantity' => 30]);
        $this->getJson('/api/transactions/'.$receiptId)->assertOk()
            ->assertJsonPath('data.product_code', 'P001')
            ->assertJsonPath('data.quantity_change', 30);

        Sanctum::actingAs(User::factory()->create(['login_id' => 'warehouse-worker', 'role' => 'worker']));
        $this->postJson('/api/receivings', $stock + [
            'operation_id' => (string) Str::uuid(), 'quantity' => 1,
        ])->assertConflict()->assertJsonPath('error.code', 'PRODUCT_DISABLED');
        $this->postJson('/api/shippings', $stock + [
            'operation_id' => (string) Str::uuid(), 'quantity' => 1,
        ])->assertOk()->assertJsonPath('data.changes.0.after', 29);
    }
}

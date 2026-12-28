<?php

namespace Tests\Feature;

use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\DB;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

// バーコードの完全一致検索を確かめる。
class ProductBarcodeTest extends TestCase
{
    use RefreshDatabase;

    protected function setUp(): void
    {
        parent::setUp();

        foreach (['P001' => '4900000000001', 'P002' => '4900000000002'] as $code => $barcode) {
            DB::table('m_products')->insert([
                'product_code' => $code,
                'product_name' => "商品{$code}",
                'barcode' => $barcode,
                'is_enabled' => true,
                'created_at' => now(),
                'updated_at' => now(),
            ]);
        }
    }

    public function test_finds_only_the_exact_barcode(): void
    {
        Sanctum::actingAs(User::factory()->create(['login_id' => 'scanner', 'role' => 'worker']));

        $this->getJson('/api/products?barcode=4900000000002')
            ->assertOk()
            ->assertJsonCount(1, 'data')
            ->assertJsonPath('data.0.product_code', 'P002');

        // 前方一致では見つからない。
        $this->getJson('/api/products?barcode=490000000000')->assertOk()->assertJsonCount(0, 'data');

        // 作業者はコードの完全一致で照会できる。管理用一覧や部分一致は利用できない。
        $this->getJson('/api/products?product_code=P001')->assertOk()
            ->assertJsonPath('data.0.product_code', 'P001');
        $this->getJson('/api/products?product_code=P00')->assertOk()->assertJsonCount(0, 'data');
        $this->getJson('/api/products')->assertForbidden();
        $this->getJson('/api/products?q=P00')->assertForbidden();
        $this->getJson('/api/products?product_code=P001&barcode=4900000000001')->assertUnprocessable();
    }

    public function test_admin_can_list_and_search_products(): void
    {
        Sanctum::actingAs(User::factory()->create(['login_id' => 'master-admin', 'role' => 'admin']));
        $this->getJson('/api/products')->assertOk()->assertJsonCount(2, 'data');
        $this->getJson('/api/products?q=001')->assertOk()->assertJsonCount(1, 'data')
            ->assertJsonPath('data.0.product_code', 'P001');
    }

    public function test_rejects_an_empty_barcode(): void
    {
        Sanctum::actingAs(User::factory()->create(['login_id' => 'scanner']));

        // 空の読み取りで全商品が返らないようにする。
        $this->getJson('/api/products?barcode=')->assertUnprocessable();
    }

    public function test_requires_login(): void
    {
        $this->getJson('/api/products?barcode=4900000000001')->assertUnauthorized();
    }
}

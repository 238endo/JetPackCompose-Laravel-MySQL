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
        Sanctum::actingAs(User::factory()->create(['login_id' => 'scanner']));

        $this->getJson('/api/products?barcode=4900000000002')
            ->assertOk()
            ->assertJsonCount(1, 'data')
            ->assertJsonPath('data.0.product_code', 'P002');

        // 前方一致では見つからない。
        $this->getJson('/api/products?barcode=490000000000')->assertOk()->assertJsonCount(0, 'data');

        // 指定がなければ、これまでどおり全件を返す。
        $this->getJson('/api/products')->assertOk()->assertJsonCount(2, 'data');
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

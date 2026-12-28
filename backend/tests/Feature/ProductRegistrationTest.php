<?php

namespace Tests\Feature;

use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\DB;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

// 商品の登録権限と、登録前・書き込み時の重複チェックを確認する。
class ProductRegistrationTest extends TestCase
{
    use RefreshDatabase;

    private const PRODUCT = [
        'product_code' => 'P003',
        'product_name' => '検証用商品',
        'barcode' => '0012345678901',
    ];

    public function test_only_administrators_can_register_products(): void
    {
        $this->postJson('/api/products', self::PRODUCT)->assertUnauthorized();
        Sanctum::actingAs(User::factory()->create(['login_id' => 'register-worker', 'role' => 'worker']));
        $this->postJson('/api/products', self::PRODUCT)->assertForbidden();
        $this->assertDatabaseEmpty('m_products');
    }

    public function test_registration_returns_a_field_error_for_duplicate_codes_and_barcodes(): void
    {
        Sanctum::actingAs(User::factory()->create(['login_id' => 'register-admin', 'role' => 'admin']));

        $this->postJson('/api/products', self::PRODUCT)->assertCreated()
            ->assertJsonPath('data.barcode', self::PRODUCT['barcode'])
            ->assertJsonPath('data.is_enabled', 1);

        $this->postJson('/api/products', array_replace(self::PRODUCT, ['barcode' => '0012345678902']))
            ->assertUnprocessable()
            ->assertJsonPath('errors.product_code.0', 'この商品コードはすでに登録されています。');
        $this->postJson('/api/products', array_replace(self::PRODUCT, ['product_code' => 'P004']))
            ->assertUnprocessable()
            ->assertJsonPath('errors.barcode.0', 'このバーコードはすでに登録されています。');

        $this->assertDatabaseCount('m_products', 1);
    }

    public function test_duplicate_created_after_validation_returns_the_same_error(): void
    {
        Sanctum::actingAs(User::factory()->create(['login_id' => 'register-admin', 'role' => 'admin']));
        $inserted = false;

        // 入力チェックが通った後、商品を書き込む直前に同じバーコードの行を差し込む。
        DB::connection()->beforeExecuting(function (string $sql) use (&$inserted) {
            if ($inserted || ! str_starts_with($sql, 'insert into `m_products`')) {
                return;
            }
            $inserted = true;
            DB::table('m_products')->insert(array_replace(self::PRODUCT, ['product_code' => 'P004']) + [
                'created_at' => now(),
                'updated_at' => now(),
            ]);
        });

        $this->postJson('/api/products', self::PRODUCT)->assertUnprocessable()
            ->assertJsonPath('errors.barcode.0', 'このバーコードはすでに登録されています。');
        $this->assertDatabaseCount('m_products', 1);
        $this->assertDatabaseHas('m_products', ['product_code' => 'P004']);
    }
}

<?php

namespace Database\Seeders;

use Illuminate\Database\Console\Seeds\WithoutModelEvents;
use Illuminate\Database\Seeder;
use Illuminate\Support\Facades\DB;

class ProductSeeder extends Seeder
{
    /**
     * Run the database seeds.
     */
    public function run(): void
    {
        // DatabaseSeeder の call() からここに来ます。実際に商品をDBへ書き込むのは次の insert() です。
        // 外側の [] は登録する商品の一覧で、内側の [] は商品1件分の列名と値です。
        DB::table('m_products')->insert([[
            'product_code' => 'P001',
            'product_name' => '水',
            'barcode' => '4900000000001',
            'is_enabled' => true,
            'created_at' => now(),
            'updated_at' => now(),
        ],
        [
            'product_code' => 'P002',
            'product_name' => 'お茶',
            'barcode' => '4900000000002',
            'is_enabled' => true,
            'created_at' => now(),
            'updated_at' => now(),
        ]]);
    }
}

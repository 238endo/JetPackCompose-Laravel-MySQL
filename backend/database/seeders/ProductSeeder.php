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
        DB::table('m_products')->insert([
            'product_code' => 'P001',
            'product_name' => '水',
            'barcode' => '4900000000001',
            'is_enabled' => true,
            'created_at' => now(),
            'updated_at' => now(),
            
        ]);
    }
}

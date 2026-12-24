<?php

namespace Database\Seeders;

use Illuminate\Database\Seeder;
use Illuminate\Support\Facades\DB;

class LocationSeeder extends Seeder
{
    public function run(): void
    {
        $now = now();

        // 照会の練習用に棚を２つ登録する。同じコードの棚があれば、登録済みの棚名を使う。
        DB::table('m_locations')->upsert([
            [
                'location_code' => 'A-01',
                'location_name' => '飲料棚１',
                'created_at' => $now,
                'updated_at' => $now,
            ],
            [
                'location_code' => 'A-02',
                'location_name' => '飲料棚２',
                'created_at' => $now,
                'updated_at' => $now,
            ],
        ], ['location_code'], ['location_code']);
    }
}

<?php

namespace Database\Seeders;

use App\Models\User;
use Illuminate\Database\Seeder;

// 練習用の一般作業者と、訂正画面を確認するための管理者を登録する。
class DemoUserSeeder extends Seeder
{
    public function run(): void
    {
        // 既存のログインIDと在庫データが参照するメールアドレスを維持する。
        // firstOrCreate は、同じIDがあれば既存ユーザーの情報をそのまま使う。
        User::firstOrCreate(['login_id' => 'legacy-1'], [
            'name' => 'Test User',
            'email' => 'test@example.com',
            'role' => 'worker',
            'password' => 'password', // Userモデルの hashed キャストでハッシュ化される。
        ]);

        // 決まったパスワードの管理者は、ローカル開発とテストに限って登録する。
        if (app()->environment('local', 'testing')) {
            User::firstOrCreate(['login_id' => 'correction-admin'], [
                'name' => 'Correction Admin',
                'email' => 'correction-admin@example.test',
                'role' => 'admin',
                'password' => 'password',
            ]);
        }
    }
}

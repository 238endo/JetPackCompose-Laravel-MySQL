<?php

namespace Database\Seeders;

use App\Models\User;
use Illuminate\Database\Seeder;

// 練習用の作業者と、訂正画面を確認するための管理者を登録する。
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

        // 追加の練習用アカウントは、ローカル開発とテストに限って登録する。
        if (app()->environment('local', 'testing')) {
            // 逆方向の同時移動を別の作業者で試せるようにする。
            // 既にこのメールの練習用ユーザーがいれば、現在のログインIDを使う。
            $secondWorkerEmail = 'testuser2@example.test';
            if (!User::where('email', $secondWorkerEmail)->exists()) {
                User::firstOrCreate(['login_id' => 'legacy-2'], [
                    'name' => 'Test User 2',
                    'email' => $secondWorkerEmail,
                    'role' => 'worker',
                    'password' => 'password',
                ]);
            }

            User::firstOrCreate(['login_id' => 'correction-admin'], [
                'name' => 'Correction Admin',
                'email' => 'correction-admin@example.test',
                'role' => 'admin',
                'password' => 'password',
            ]);
        }
    }
}

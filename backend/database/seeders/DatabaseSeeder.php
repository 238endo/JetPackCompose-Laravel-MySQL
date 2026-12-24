<?php

namespace Database\Seeders;

use App\Models\User;
use Illuminate\Database\Console\Seeds\WithoutModelEvents;
use Illuminate\Database\Seeder;

class DatabaseSeeder extends Seeder
{
    use WithoutModelEvents;

    // 普段は DatabaseSeeder を入口にして、必要なSeederを call() で順番に呼ぶ形が公式の基本パターンです。

    /**
     * 開発用データの登録を始めるメソッドです。
     *
     *   1. migrate:fresh --seed はテーブルを作り直した後、内部で db:seed を実行します。
     *   2. --seeder の指定がなければ、Laravelは既定値の
     *      Database\Seeders\DatabaseSeeder を選び、その run() を呼びます。
     */
    public function run(): void
    {
        // User::factory(10)->create();

        User::factory()->create([
            'name' => 'Test User',
            'email' => 'test@example.com',
            // ログインに使う作業者ID（必須）。パスワードは UserFactory の初期値 'password'。
            'login_id' => 'legacy-1',
        ]);

        // $this->call(...) は、今動いている DatabaseSeeder のメソッドを呼ぶ書き方です。
        //   C#の this.Call(...) に相当します。call() は親クラス Seeder から受け継いだLaravelのメソッドです。
        //
        // ProductSeeder::class は名前空間付きのクラス名を文字列にします。
        //   実際に渡る値は「Database\Seeders\ProductSeeder」です。
        //   C#では typeof(ProductSeeder).FullName に近く、名前空間の区切りはドットになります。
        //
        // call() は受け取ったクラス名から ProductSeeder のインスタンスを作り、その run() を実行します。
        //   実行のイメージはC#の new ProductSeeder().Run() です。
        //   実際に商品を登録する insert() は ProductSeeder の run() の中にあります。
        $this->call(ProductSeeder::class);
        $this->call(LocationSeeder::class);
        // 商品・棚・ユーザーを使うので、最後に呼ぶ。
        $this->call(InventorySeeder::class);

        /* 今後のイメージ図
        $this->call([
            ProductSeeder::class,
            LocationSeeder::class,
            InventorySeeder::class,
        ]);

        */
    }
}

<?php

namespace Database\Seeders;

use App\Models\User;
use App\Services\StockAdjustment;
use Illuminate\Database\Seeder;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;
use RuntimeException;

// 在庫移動の練習用データ。実際の入庫処理を呼び、在庫・履歴・操作記録をそろえて登録する。
class InventorySeeder extends Seeder
{
    public function run(StockAdjustment $stock): void
    {
        $user = User::where('email', 'test@example.com')->firstOrFail();

        foreach (['A-01' => 30, 'A-02' => 10] as $locationCode => $quantity) {
            // すでに在庫がある棚には追加しない（単独で再実行しても数量が増えない）。
            $exists = DB::table('t_inventories')
                ->join('m_products', 'm_products.id', '=', 't_inventories.product_id')
                ->join('m_locations', 'm_locations.id', '=', 't_inventories.location_id')
                ->where('product_code', 'P001')
                ->where('location_code', $locationCode)
                ->exists();
            if ($exists) {
                continue;
            }

            $request = Request::create('/api/receivings', 'POST', [
                'operation_id' => (string) Str::uuid(),
                'product_code' => 'P001',
                'location_code' => $locationCode,
                'quantity' => $quantity,
            ]);
            $request->setUserResolver(fn () => $user);

            $response = $stock->apply($request, 'in');
            if (! $response->isSuccessful()) {
                throw new RuntimeException('在庫の登録に失敗しました: '.$response->getContent());
            }
        }
    }
}
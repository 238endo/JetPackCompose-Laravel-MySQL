<?php

namespace Tests\Feature;

use App\Models\User;
use Database\Seeders\LocationSeeder;
use Database\Seeders\ProductSeeder;
use Illuminate\Foundation\Testing\DatabaseMigrations;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;
use Laravel\Sanctum\Sanctum;
use Symfony\Component\Process\Process;
use Tests\TestCase;

// 別々のMySQL接続を使い、同じ在庫を２人が同時に出庫するときの結果を確認する。
class ShippingConcurrencyTest extends TestCase
{
    use DatabaseMigrations;

    public function test_only_one_concurrent_shipment_can_use_the_same_stock(): void
    {
        $this->seed([ProductSeeder::class, LocationSeeder::class]);
        $workers = [
            User::factory()->create(['login_id' => 'shipping-worker-a']),
            User::factory()->create(['login_id' => 'shipping-worker-b']),
        ];
        Sanctum::actingAs($workers[0]);
        $stock = ['product_code' => 'P001', 'location_code' => 'A-01'];
        $this->postJson('/api/receivings', $stock + ['operation_id' => (string) Str::uuid(), 'quantity' => 10])->assertOk();

        // 商品を停止しても、残在庫は出庫できる。
        DB::table('m_products')->where('product_code', 'P001')->update(['is_enabled' => false]);

        $workers = array_map(fn (User $worker) => $this->shippingProcess(
            $worker->createToken('shipping-test')->plainTextToken,
            $stock + ['operation_id' => (string) Str::uuid(), 'quantity' => 8],
        ), $workers);

        try {
            // テスト側が棚の行を一時的にロックし、２リクエストを同じSELECT FOR UPDATEまで進める。
            DB::transaction(function () use ($workers) {
                DB::table('t_inventories')->lockForUpdate()->first();
                foreach ($workers as $worker) {
                    $worker->start();
                    $this->assertTrue($worker->waitUntil(fn ($type, $output) => str_contains($output, 'READY')));
                }
            });

            $statuses = [];
            foreach ($workers as $worker) {
                $worker->wait();
                $this->assertTrue($worker->isSuccessful(), $worker->getErrorOutput());
                $statuses[] = (int) str($worker->getOutput())->after('READY')->trim()->toString();
            }

            sort($statuses);
            $this->assertSame([200, 409], $statuses);
        } finally {
            foreach ($workers as $worker) {
                $worker->stop();
            }
        }

        $this->assertDatabaseHas('t_inventories', ['quantity' => 2, 'version' => 2]);
        $this->assertDatabaseHas('t_inventory_operations', ['operation_type' => 'out', 'status' => 'succeeded']);
        $this->assertDatabaseHas('t_inventory_operations', ['operation_type' => 'out', 'status' => 'rejected']);
        $this->assertSame(1, DB::table('t_inventory_transactions')->where('quantity_change', -8)->count());
        $this->assertDatabaseCount('t_inventory_transactions', 2); // 入庫が１件、出庫が１件。
    }

    private function shippingProcess(string $token, array $payload): Process
    {
        // 実際のAPIルートとSanctumを、親プロセスとは別のアプリ・DB接続で通す。
        $worker = <<<'PHP'
            require 'vendor/autoload.php';
            $app = require 'bootstrap/app.php';
            $kernel = $app->make(Illuminate\Contracts\Http\Kernel::class);
            $kernel->bootstrap();
            Illuminate\Support\Facades\DB::connection()->beforeExecuting(function (string $sql) {
                if (str_starts_with($sql, 'select * from `t_inventories`') && str_contains($sql, 'for update')) {
                    echo "READY\n";
                    flush();
                }
            });
            $request = Illuminate\Http\Request::create('/api/shippings', 'POST', [], [], [], [
                'CONTENT_TYPE' => 'application/json',
                'HTTP_ACCEPT' => 'application/json',
                'HTTP_AUTHORIZATION' => 'Bearer '.getenv('MINIWMS_TEST_TOKEN'),
            ], $argv[1]);
            echo $kernel->handle($request)->getStatusCode().PHP_EOL;
            PHP;

        return new Process(
            [PHP_BINARY, '-r', $worker, json_encode($payload, JSON_THROW_ON_ERROR)],
            base_path(),
            ['DB_DATABASE' => DB::connection()->getDatabaseName(), 'MINIWMS_TEST_TOKEN' => $token],
            timeout: 20,
        );
    }
}

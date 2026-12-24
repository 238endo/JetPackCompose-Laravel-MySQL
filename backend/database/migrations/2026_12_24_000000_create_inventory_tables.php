<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        // 棚のコードは、入庫する棚を探すときに使う。
        Schema::create('m_locations', function (Blueprint $table) {
            $table->bigInteger('id', autoIncrement: true)->primary();
            $table->string('location_code', 20)->unique();
            $table->string('location_name', 100);
            $table->timestamp('created_at');
            $table->timestamp('updated_at');
        });

        // 商品と棚の組み合わせにつき、現在庫を1行だけ持つ。
        Schema::create('t_inventories', function (Blueprint $table) {
            $table->bigInteger('id', autoIncrement: true)->primary();
            $table->bigInteger('product_id');
            $table->bigInteger('location_id');
            $table->integer('quantity')->default(0);
            $table->bigInteger('version')->default(0);
            $table->timestamp('created_at');
            $table->timestamp('updated_at');

            $table->foreign('product_id')->references('id')->on('m_products');
            $table->foreign('location_id')->references('id')->on('m_locations');
            $table->unique(['product_id', 'location_id']);
            $table->index(['location_id', 'product_id']);
        });
        DB::statement('ALTER TABLE t_inventories ADD CONSTRAINT chk_inventory_quantity CHECK (quantity >= 0)');

        // 端末で発行した操作IDと、作業者・入力内容・結果をまとめて保存する。
        Schema::create('t_inventory_operations', function (Blueprint $table) {
            $table->uuid('id')->primary();
            // Laravel標準の users.id に合わせて符号なしBIGINTを使う。
            $table->foreignId('user_id')->constrained('users');
            $table->enum('operation_type', ['in', 'out', 'move', 'correct']);
            $table->json('request_data');
            $table->enum('status', ['pending', 'succeeded', 'rejected']);
            $table->json('result_data')->nullable();
            $table->timestamp('created_at');
            $table->timestamp('completed_at')->nullable();
        });

        // 1行が、1つの棚の在庫で起きた1回の増減。入庫なら正の数量を記録する。
        Schema::create('t_inventory_transactions', function (Blueprint $table) {
            $table->bigInteger('id', autoIncrement: true)->primary();
            $table->uuid('operation_id');
            $table->bigInteger('inventory_id');
            $table->integer('quantity_change');
            $table->bigInteger('original_transaction_id')->nullable();
            $table->string('correction_reason', 255)->nullable();
            $table->timestamp('created_at');

            $table->foreign('operation_id')->references('id')->on('t_inventory_operations');
            $table->foreign('inventory_id')->references('id')->on('t_inventories');
            $table->foreign('original_transaction_id')->references('id')->on('t_inventory_transactions');
            $table->unique(['operation_id', 'inventory_id'], 'inventory_transactions_operation_inventory_unique');
            $table->index(['inventory_id', 'created_at']);
        });
        DB::statement('ALTER TABLE t_inventory_transactions ADD CONSTRAINT chk_inventory_quantity_change CHECK (quantity_change <> 0)');
    }

    public function down(): void
    {
        // 外部キーで参照する子テーブルから順に削除する。
        Schema::dropIfExists('t_inventory_transactions');
        Schema::dropIfExists('t_inventory_operations');
        Schema::dropIfExists('t_inventories');
        Schema::dropIfExists('m_locations');
    }
};

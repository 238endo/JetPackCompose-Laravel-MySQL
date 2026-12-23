<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;
use Illuminate\Support\Facades\DB;

return new class extends Migration
{
    /**
     * ユーザーを残したまま、ログイン用の作業者IDと権限を追加する。
     */
    public function up(): void
    {
        Schema::table('users', function (Blueprint $table) {
            // 既存ユーザーにはまだ作業者IDがないので、列を追加する時点では NULL を許可する。
            // unique() で、同じ作業者IDが2人に登録されるのを防ぐ。
            $table->string('login_id', 50)->nullable()->unique();

            // 権限は worker（一般作業者）か admin（管理者）。指定がなければ worker にする。
            $table->enum('role', ['worker', 'admin'])->default('worker');
        });

        // 作業者IDがまだ NULL のユーザーに、既存の id を使って仮の作業者IDを入れる。
        // CONCAT は文字をつなげるMySQLの関数。たとえば id が 1 の行には legacy-1 が入る。
        DB::table('users')->whereNull('login_id')->update([
            'login_id' => DB::raw("CONCAT('legacy-', id)"),
        ]);

        Schema::table('users', function (Blueprint $table) {
            // 既存ユーザー全員に作業者IDが入ったので、ここで既存の列を NOT NULL（必須）に変える。
            $table->string('login_id', 50)->change();
        });
    }

    /**
     * ロールバック時に、このマイグレーションで追加した列を取り除く。
     */
    public function down(): void
    {
        Schema::table('users', function (Blueprint $table) {
            // 巻き戻すときは、追加した重複禁止の制約と2列を削除する。
            $table->dropUnique(['login_id']);
            $table->dropColumn(['login_id', 'role']);
        });
    }
};

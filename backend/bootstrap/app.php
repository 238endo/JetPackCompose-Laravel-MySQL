<?php

use Illuminate\Foundation\Application;
use Illuminate\Foundation\Configuration\Exceptions;
use Illuminate\Foundation\Configuration\Middleware;

// 覚えるのは、「api: にファイルを渡す → $apiPrefix の初期値 'api' が使われる → prefix で付く」 という流れだけで十分です。
return Application::configure(basePath: dirname(__DIR__))
    ->withRouting(
        web: __DIR__.'/../routes/web.php',
        // routes/api.php のルートには、自動で /api が付く（apiPrefix のデフォルト値が 'api'）
        // 例: Route::get('/products') → /api/products → ProductController@index
        // 変更する場合は、ここに apiPrefix: 'api/v1' のように指定する
        api: __DIR__.'/../routes/api.php',
        commands: __DIR__.'/../routes/console.php',
        health: '/up',
    )
    ->withMiddleware(function (Middleware $middleware): void {
        //
    })
    ->withExceptions(function (Exceptions $exceptions): void {
        //
    })->create();

/* MEMO
----------------------------------------------------------------------------------

// web: __DIR__.'/../routes/web.php', の読み方
//
// web:                   「web」という名前の引数に、右の値を渡す（名前付き引数）
// __DIR__                このコードが書かれているファイルがあるフォルダ
// .                      文字列をつなげる（JavaScript の + にあたる）
// '/../routes/web.php'   .. で1つ上に戻り、routes の中の web.php
// ,                      次の引数との区切り
//
// 意味：Web用のルート（URLと処理の対応表）は routes/web.php に書いてある
web: __DIR__.'/../routes/web.php',

----------------------------------------------------------------------------------

場所	        触る頻度	触る場面の例
withRouting	    ほぼない	ルートファイルを増やす、/api を /api/v1 に変える
withMiddleware	ときどき	認証や権限チェックなど、リクエストの共通処理を追加・設定する
withExceptions	ときどき	APIのエラーを返すJSONの形を統一する

----------------------------------------------------------------------------------

普段の開発で主に編集するのは、次のファイルです。

routes/api.php：URLを追加する
app/Http/Controllers/：処理を書く
app/Models/：データを扱う
database/migrations/：テーブルを定義する

----------------------------------------------------------------------------------
*/
<?php

// このファイルはパッシブです。 受け身です。

use Illuminate\Http\Request;
use Illuminate\Support\Facades\Route;
use App\Http\Controllers\ProductController;
use App\Http\Controllers\AuthController;

Route::get('/user', function (Request $request) {
    return $request->user();
})->middleware('auth:sanctum');

Route::post('/login', [AuthController::class, 'login'])
    ->middleware('throttle:5,1'); // 1分間に5回までの制限をかける。5回以上は429 Too Many Requests を返す。

Route::get('/products', [ProductController::class, 'index'])
    ->middleware('auth:sanctum'); // Authenticate.phpが呼ばれる。ブラウザからのアクセスは、expectsJson=true なので、JSONでエラーを返す。Androidからのアクセスは、Bearerトークンがないと401 Unauthorizedを返す。
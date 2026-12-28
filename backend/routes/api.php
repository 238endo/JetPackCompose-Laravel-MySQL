<?php

// このファイルはパッシブです。 受け身です。

use Illuminate\Http\Request;
use Illuminate\Support\Facades\Route;
use App\Http\Controllers\ProductController;
use App\Http\Controllers\AuthController;
use App\Http\Controllers\CorrectionController;
use App\Http\Controllers\InventoryLookupController;
use App\Http\Controllers\ReceivingController;
use App\Http\Controllers\ShippingController;
use App\Http\Controllers\TransferController;
use App\Http\Controllers\OperationController;
use App\Http\Controllers\LocationController;

Route::get('/user', function (Request $request) {
    return $request->user();
})->middleware('auth:sanctum');

Route::post('/login', [AuthController::class, 'login'])
    ->middleware('throttle:5,1'); // 1分間に5回までの制限をかける。5回以上は429 Too Many Requests を返す。

Route::get('/products', [ProductController::class, 'index'])
    ->middleware('auth:sanctum'); // Authenticate.phpが呼ばれる。ブラウザからのアクセスは、expectsJson=true なので、JSONで500エラーを返す。Androidからのアクセスは、Bearerトークンがないと401 Unauthorizedを返す。

Route::post('/receivings', [ReceivingController::class, 'store'])->middleware('auth:sanctum');
Route::post('/shippings', [ShippingController::class, 'store'])->middleware('auth:sanctum');
Route::post('/transfers', [TransferController::class, 'store'])->middleware('auth:sanctum');

Route::middleware('auth:sanctum')->group(function () {
    Route::post('/products', [ProductController::class, 'store']);
    Route::patch('/products/{id}', [ProductController::class, 'update'])->whereNumber('id');
    Route::get('/locations', [LocationController::class, 'index']);
    Route::post('/locations', [LocationController::class, 'store']);
    Route::patch('/locations/{id}', [LocationController::class, 'update'])->whereNumber('id');
    Route::post('/logout', [AuthController::class, 'logout']);
    Route::post('/corrections', [CorrectionController::class, 'store']);
    Route::get('/operations/{operationId}', [OperationController::class, 'show'])->whereUuid('operationId');
    Route::get('/inventory-options', [InventoryLookupController::class, 'options']);
    Route::get('/inventories', [InventoryLookupController::class, 'inventories']);
    Route::get('/transactions', [InventoryLookupController::class, 'transactions']);
    Route::get('/transactions/{id}', [InventoryLookupController::class, 'transaction'])->whereNumber('id');
});

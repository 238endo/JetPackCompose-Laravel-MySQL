<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;

class Product extends Model
{
    // 自分のクラスと子クラスから使えるように protected にしています。
    protected $table = 'm_products';
}

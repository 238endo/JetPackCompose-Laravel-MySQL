<?php

namespace App\Http\Controllers;

use Illuminate\Database\Query\Builder;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Carbon;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Validator;

// 現在庫・在庫履歴を読み取り、商品名、棚名、作業者名を合わせて返す。
class InventoryLookupController extends Controller
{
    public function options(Request $request): JsonResponse
    {
        // 入庫の候補では使用停止商品を外す。照会では残在庫や履歴を探せるよう含める。
        $products = DB::table('m_products')
            ->when($request->boolean('receivable'), fn (Builder $query) => $query->where('is_enabled', true))
            ->orderBy('product_code')
            ->get(['product_code as code', 'product_name as name']);
        $locations = DB::table('m_locations')->orderBy('location_code')
            ->get(['location_code as code', 'location_name as name']);

        return response()->json(['data' => ['products' => $products, 'locations' => $locations]]);
    }

    public function inventories(Request $request): JsonResponse
    {
        $validator = Validator::make($request->query(), [
            'product_code' => ['required_without:location_code', 'nullable', 'string', 'max:20'],
            'location_code' => ['required_without:product_code', 'nullable', 'string', 'max:20'],
        ]);
        if ($validator->fails()) {
            return $this->error('INVALID_INPUT', $validator->errors()->first(), 422);
        }

        $productCode = $validator->validated()['product_code'] ?? null;
        $locationCode = $validator->validated()['location_code'] ?? null;
        if ($productCode !== null && ! DB::table('m_products')->where('product_code', $productCode)->exists()) {
            return $this->error('PRODUCT_NOT_FOUND', '商品が見つかりません。', 404);
        }
        if ($locationCode !== null && ! DB::table('m_locations')->where('location_code', $locationCode)->exists()) {
            return $this->error('LOCATION_NOT_FOUND', '棚が見つかりません。', 404);
        }

        // 現在庫が持つ商品ID・棚IDから、各マスタのコードと名前を取得する。
        $query = DB::table('t_inventories as i')
            ->join('m_products as p', 'p.id', '=', 'i.product_id')
            ->join('m_locations as l', 'l.id', '=', 'i.location_id');
        $this->filterCodes($query, $productCode, $locationCode);

        $items = $query->orderBy('p.product_code')->orderBy('l.location_code')->get([
            'p.product_code', 'p.product_name', 'l.location_code', 'l.location_name', 'i.quantity', 'i.version',
        ]);
        $data = ['items' => $items];
        if ($productCode !== null) {
            $data['total_quantity'] = $items->sum('quantity');
        }

        return response()->json(['data' => $data]);
    }

    public function transactions(Request $request): JsonResponse
    {
        $validator = Validator::make($request->query(), [
            'product_code' => ['nullable', 'string', 'max:20'],
            'location_code' => ['nullable', 'string', 'max:20'],
            'from' => ['nullable', 'date'],
            'to' => ['nullable', 'date'],
            'operation_type' => ['nullable', 'in:in,out,move,correct'],
        ]);
        if ($validator->fails()) {
            return $this->error('INVALID_INPUT', $validator->errors()->first(), 422);
        }

        $filters = $validator->validated();
        $query = $this->historyQuery();
        $this->filterCodes($query, $filters['product_code'] ?? null, $filters['location_code'] ?? null);
        $from = isset($filters['from']) ? Carbon::parse($filters['from'], 'UTC')->utc() : null;
        $to = isset($filters['to']) ? Carbon::parse($filters['to'], 'UTC')->utc() : null;
        if ($from !== null && $to !== null && $from >= $to) {
            return $this->error('INVALID_INPUT', '終了日時は開始日時より後にしてください。', 422);
        }
        if ($from !== null) {
            $query->where('h.created_at', '>=', $from);
        }
        if ($to !== null) {
            $query->where('h.created_at', '<', $to);
        }
        if (isset($filters['operation_type'])) {
            $query->where('o.operation_type', $filters['operation_type']);
        }

        $history = $query->orderByDesc('h.created_at')->orderByDesc('h.id')->get()
            ->map(fn ($row) => $this->historyItem($row));

        return response()->json(['data' => $history]);
    }

    public function transaction(string $id): JsonResponse
    {
        $row = $this->historyQuery()->where('h.id', $id)->first();
        if ($row === null) {
            return $this->error('TRANSACTION_NOT_FOUND', '在庫履歴が見つかりません。', 404);
        }

        $related = DB::table('t_inventory_transactions')->where('id', '<>', $row->id);
        $data = $this->historyItem($row) + ['correction_reason' => $row->correction_reason];
        if ($row->operation_type === 'move') {
            $relatedIds = $related->where('operation_id', $row->operation_id)->orderBy('id')->pluck('id');
        } elseif ($row->operation_type === 'in' || $row->original_transaction_id !== null) {
            $originalId = $row->original_transaction_id ?? $row->id;
            $relatedIds = $related->where(fn ($query) => $query->where('id', $originalId)
                ->orWhere('original_transaction_id', $originalId))->orderBy('id')->pluck('id');
        } else {
            $relatedIds = [];
        }
        $data['related_transaction_ids'] = $relatedIds;
        if ($row->operation_type === 'in') {
            $data['effective_quantity'] = $row->quantity_change + DB::table('t_inventory_transactions')
                ->where('original_transaction_id', $row->id)->sum('quantity_change');
            $data['quantity'] = $row->quantity;
            $data['version'] = $row->version;
        }

        return response()->json(['data' => $data]);
    }

    private function historyQuery(): Builder
    {
        // 履歴の操作IDを使い、操作の種類と作業者名を取得する。
        return DB::table('t_inventory_transactions as h')
            ->join('t_inventory_operations as o', 'o.id', '=', 'h.operation_id')
            ->join('users as u', 'u.id', '=', 'o.user_id')
            ->join('t_inventories as i', 'i.id', '=', 'h.inventory_id')
            ->join('m_products as p', 'p.id', '=', 'i.product_id')
            ->join('m_locations as l', 'l.id', '=', 'i.location_id')
            ->select([
                'h.id', 'h.operation_id', 'o.operation_type', 'h.created_at', 'u.id as user_id', 'u.name as user_name',
                'p.product_code', 'p.product_name', 'l.location_code', 'h.quantity_change',
                'h.original_transaction_id', 'h.correction_reason', 'i.quantity', 'i.version',
            ]);
    }

    private function filterCodes(Builder $query, ?string $productCode, ?string $locationCode): void
    {
        if ($productCode !== null) {
            $query->where('p.product_code', $productCode);
        }
        if ($locationCode !== null) {
            $query->where('l.location_code', $locationCode);
        }
    }

    private function historyItem(object $row): array
    {
        return [
            'id' => $row->id,
            'operation_id' => $row->operation_id,
            'operation_type' => $row->operation_type,
            'created_at' => Carbon::parse($row->created_at, 'UTC')->toIso8601String(),
            'user' => ['id' => $row->user_id, 'name' => $row->user_name],
            'product_code' => $row->product_code,
            'product_name' => $row->product_name,
            'location_code' => $row->location_code,
            'quantity_change' => $row->quantity_change,
        ];
    }

    private function error(string $code, string $message, int $status): JsonResponse
    {
        return response()->json(['error' => ['code' => $code, 'message' => $message]], $status);
    }
}

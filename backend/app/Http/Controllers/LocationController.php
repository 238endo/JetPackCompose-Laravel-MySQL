<?php

namespace App\Http\Controllers;

use Illuminate\Database\UniqueConstraintViolationException;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Validation\Rule;
use Illuminate\Validation\ValidationException;

// 棚マスタの検索・登録・名称変更を扱う。現在庫と履歴は棚IDで参照する。
class LocationController extends Controller
{
    private const DUPLICATE_CODE = 'この棚コードはすでに登録されています。';

    public function index(Request $request): JsonResponse
    {
        $filters = $request->validate([
            'location_code' => ['sometimes', 'required', 'string', 'max:20', 'prohibits:q'],
            'q' => ['sometimes', 'required', 'string', 'max:100'],
        ]);

        $query = DB::table('m_locations')->orderBy('location_code');
        if (isset($filters['location_code'])) {
            $query->where('location_code', $filters['location_code']);
        } else {
            $this->requireAdmin($request);
            if (isset($filters['q'])) {
                $pattern = '%'.addcslashes($filters['q'], '\\%_').'%';
                $query->where(fn ($query) => $query->where('location_code', 'like', $pattern)
                    ->orWhere('location_name', 'like', $pattern));
            }
        }

        return response()->json(['data' => $query->get(['id', 'location_code', 'location_name'])]);
    }

    public function store(Request $request): JsonResponse
    {
        $this->requireAdmin($request);
        $input = $request->validate([
            'location_code' => ['required', 'string', 'max:20', Rule::unique('m_locations', 'location_code')],
            'location_name' => ['required', 'string', 'max:100'],
        ], ['location_code.unique' => self::DUPLICATE_CODE]);

        try {
            $id = DB::table('m_locations')->insertGetId($input + [
                'created_at' => now(),
                'updated_at' => now(),
            ]);
        } catch (UniqueConstraintViolationException) {
            // 同時に同じ棚コードを登録した場合も、DBの重複拒否を入力エラーとして返す。
            throw ValidationException::withMessages(['location_code' => self::DUPLICATE_CODE]);
        }

        return response()->json(['data' => ['id' => $id] + $input], 201);
    }

    public function update(Request $request, string $id): JsonResponse
    {
        $this->requireAdmin($request);
        $input = $request->validate(['location_name' => ['required', 'string', 'max:100']]);
        $shelves = DB::table('m_locations')->where('id', $id);
        $shelf = $shelves->first(['id', 'location_code', 'location_name']);
        abort_if($shelf === null, 404, '棚が見つかりません。');

        $shelves->update($input + ['updated_at' => now()]);
        $shelf->location_name = $input['location_name'];

        return response()->json(['data' => $shelf]);
    }

    private function requireAdmin(Request $request): void
    {
        abort_unless($request->user()->role === 'admin', 403, '管理者権限が必要です。');
    }
}

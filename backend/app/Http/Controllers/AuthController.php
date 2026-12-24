<?php

namespace App\Http\Controllers;

use App\Models\User;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Hash;

class AuthController extends Controller
{
    // 今の通信で使ったトークンだけを削除する。以後、そのトークンは401になる（API002）。
    public function logout(Request $request): \Illuminate\Http\Response
    {
        $request->user()->currentAccessToken()->delete();

        return response()->noContent();
    }

    public function login(Request $request): JsonResponse
    {
        // 受け取ったJSONに作業者IDとパスワードが入っているか確認する。
        /*
        public class LoginRequest
        {
            [Required]
            [StringLength(50)]
            [JsonPropertyName("login_id")]
            public string LoginId { get; set; } = "";

            [Required]
            public string Password { get; set; } = "";
        }
        */
        $credentials = $request->validate([
            'login_id' => ['required', 'string', 'max:50'],
            'password' => ['required', 'string'],
        ]);

        // 作業者IDで users テーブルから1人探す。
        $user = User::where('login_id', $credentials['login_id'])->first();

        // 入力されたパスワードを、DBに保存したハッシュと照合する。
        if ($user === null || !Hash::check($credentials['password'], $user->password)) {
            return response()->json([
                'error' => [
                    'code' => 'INVALID_CREDENTIALS',
                    'message' => '作業者IDまたはパスワードが正しくありません。',
                ],
            ], 401);
        }

        // 照合に成功したユーザーにだけ、Androidが次の通信で使うトークンを発行する。
        $token = $user->createToken('miniwms-android')->plainTextToken;

        return response()->json([
            'data' => [
                'token' => $token,
                'user' => [
                    'id' => $user->id,
                    'name' => $user->name,
                    'role' => $user->role,
                ],
            ],
        ]);
    }
}
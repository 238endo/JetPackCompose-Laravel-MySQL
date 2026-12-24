<?php

namespace Tests\Feature;

use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Tests\TestCase;

// ログアウトしたトークンだけが使えなくなることを確かめる。
class LogoutTest extends TestCase
{
    use RefreshDatabase;

    public function test_only_the_used_token_is_revoked(): void
    {
        $user = User::factory()->create(['login_id' => 'logout-worker']);
        $used = $user->createToken('device-a')->plainTextToken;
        $other = $user->createToken('device-b')->plainTextToken;

        $this->withToken($used)->postJson('/api/logout')->assertNoContent();
        $this->assertDatabaseCount('personal_access_tokens', 1);

        // テスト内では認証済みユーザーが残るので、忘れさせてから次の通信をする。
        $this->app['auth']->forgetGuards();
        $this->withToken($used)->getJson('/api/user')->assertUnauthorized();

        $this->app['auth']->forgetGuards();
        $this->withToken($other)->getJson('/api/user')->assertOk();
    }

    public function test_logout_requires_a_token(): void
    {
        $this->postJson('/api/logout')->assertUnauthorized();
    }
}
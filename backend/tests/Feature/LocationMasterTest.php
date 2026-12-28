<?php

namespace Tests\Feature;

use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class LocationMasterTest extends TestCase
{
    use RefreshDatabase;

    public function test_admin_can_register_search_and_rename_a_shelf(): void
    {
        Sanctum::actingAs(User::factory()->create(['login_id' => 'shelf-admin', 'role' => 'admin']));
        $shelf = ['location_code' => 'TEST-01', 'location_name' => '検証棚'];
        $id = $this->postJson('/api/locations', $shelf)->assertCreated()
            ->assertJsonPath('data.location_name', '検証棚')->json('data.id');

        $this->postJson('/api/locations', $shelf)->assertUnprocessable()->assertJsonValidationErrors('location_code');
        $this->getJson('/api/locations?q=ST-01')->assertOk()->assertJsonCount(1, 'data');
        $this->patchJson('/api/locations/'.$id, ['location_name' => '棚名変更後'])->assertOk()
            ->assertJsonPath('data.location_code', 'TEST-01')
            ->assertJsonPath('data.location_name', '棚名変更後');
        $this->assertDatabaseHas('m_locations', [
            'id' => $id, 'location_code' => 'TEST-01', 'location_name' => '棚名変更後',
        ]);
    }

    public function test_worker_has_exact_lookup_access_only(): void
    {
        Sanctum::actingAs(User::factory()->create(['login_id' => 'shelf-worker', 'role' => 'worker']));
        $this->getJson('/api/locations?location_code=TEST-01')->assertOk()->assertJsonCount(0, 'data');
        $this->getJson('/api/locations')->assertForbidden();
        $this->getJson('/api/locations?q=TEST')->assertForbidden();
        $this->postJson('/api/locations', ['location_code' => 'TEST-01', 'location_name' => '検証棚'])->assertForbidden();
        $this->patchJson('/api/locations/1', ['location_name' => '棚名変更後'])->assertForbidden();
    }
}

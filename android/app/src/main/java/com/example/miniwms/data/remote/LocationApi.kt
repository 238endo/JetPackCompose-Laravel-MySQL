// 棚マスタの検索、登録、名称変更に使うAPIとJSONの形。
package com.example.miniwms.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

data class LocationItem(
    val id: Long,
    @SerializedName("location_code") val code: String,
    @SerializedName("location_name") val name: String
)

data class LocationsResponse(val data: List<LocationItem>)
data class LocationResponse(val data: LocationItem)
data class LocationRequest(
    @SerializedName("location_code") val code: String? = null,
    @SerializedName("location_name") val name: String
)

interface LocationApi {
    @Headers("Accept: application/json")
    @GET("api/locations")
    suspend fun list(
        @Header("Authorization") authorization: String,
        @Query("q") search: String?
    ): LocationsResponse

    @Headers("Accept: application/json")
    @POST("api/locations")
    suspend fun register(@Header("Authorization") authorization: String, @Body request: LocationRequest): LocationResponse

    @Headers("Accept: application/json")
    @PATCH("api/locations/{id}")
    suspend fun rename(
        @Header("Authorization") authorization: String,
        @Path("id") id: Long,
        @Body request: LocationRequest
    ): LocationResponse
}

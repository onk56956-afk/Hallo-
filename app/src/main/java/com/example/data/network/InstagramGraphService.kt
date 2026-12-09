package com.example.data.network

import android.net.Uri
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class FbAccountsResponse(
    val data: List<FbPageItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class FbPageItem(
    val id: String = "",
    val name: String = "",
    @Json(name = "instagram_business_account") val instagramBusinessAccount: IgAccountRef? = null
)

@JsonClass(generateAdapter = true)
data class IgAccountRef(
    val id: String = ""
)

@JsonClass(generateAdapter = true)
data class IgProfileResponse(
    val id: String = "",
    val username: String = "",
    val name: String? = null,
    @Json(name = "followers_count") val followersCount: Long = 0L,
    @Json(name = "follows_count") val followsCount: Long = 0L,
    @Json(name = "media_count") val mediaCount: Long = 0L,
    @Json(name = "profile_picture_url") val profilePictureUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class IgMediaListResponse(
    val data: List<IgMediaItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class IgMediaItem(
    val id: String = "",
    val caption: String? = null,
    @Json(name = "media_type") val mediaType: String? = null,
    @Json(name = "media_url") val mediaUrl: String? = null,
    @Json(name = "thumbnail_url") val thumbnailUrl: String? = null,
    val timestamp: String? = null,
    @Json(name = "like_count") val likeCount: Long = 0L,
    @Json(name = "comments_count") val commentsCount: Long = 0L
)

@JsonClass(generateAdapter = true)
data class IgInsightsResponse(
    val data: List<IgInsightMetric> = emptyList()
)

@JsonClass(generateAdapter = true)
data class IgInsightMetric(
    val name: String = "",
    val values: List<IgInsightValue> = emptyList()
)

@JsonClass(generateAdapter = true)
data class IgInsightValue(
    val value: Long = 0L
)

@JsonClass(generateAdapter = true)
data class IgContainerResponse(
    val id: String = ""
)

interface InstagramGraphApi {
    @GET("me/accounts")
    suspend fun getConnectedPages(
        @Query("fields") fields: String = "id,name,instagram_business_account",
        @Query("access_token") accessToken: String
    ): FbAccountsResponse

    @GET("{igUserId}")
    suspend fun getIgProfile(
        @Path("igUserId") igUserId: String,
        @Query("fields") fields: String = "id,username,name,followers_count,follows_count,media_count,profile_picture_url",
        @Query("access_token") accessToken: String
    ): IgProfileResponse

    @GET("me")
    suspend fun getInstagramMe(
        @Query("fields") fields: String = "id,username,followers_count,media_count,profile_picture_url",
        @Query("access_token") accessToken: String
    ): IgProfileResponse

    @GET("{igUserId}/media")
    suspend fun getRecentMedia(
        @Path("igUserId") igUserId: String,
        @Query("fields") fields: String = "id,caption,media_type,media_url,thumbnail_url,timestamp,like_count,comments_count",
        @Query("limit") limit: Int = 12,
        @Query("access_token") accessToken: String
    ): IgMediaListResponse

    @GET("{mediaId}/insights")
    suspend fun getMediaInsights(
        @Path("mediaId") mediaId: String,
        @Query("metric") metric: String = "impressions,reach,plays",
        @Query("access_token") accessToken: String
    ): IgInsightsResponse

    @POST("{igUserId}/media")
    suspend fun createMediaContainer(
        @Path("igUserId") igUserId: String,
        @Query("media_type") mediaType: String? = null,
        @Query("image_url") imageUrl: String? = null,
        @Query("video_url") videoUrl: String? = null,
        @Query("caption") caption: String? = null,
        @Query("access_token") accessToken: String
    ): IgContainerResponse

    @POST("{igUserId}/media_publish")
    suspend fun publishMediaContainer(
        @Path("igUserId") igUserId: String,
        @Query("creation_id") creationId: String,
        @Query("access_token") accessToken: String
    ): IgContainerResponse
}

object InstagramGraphClient {
    const val REDIRECT_URI = "himanshuai://instagram-callback"

    private val okHttp = OkHttpClient.Builder()
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        })
        .build()

    val facebookGraphApi: InstagramGraphApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://graph.facebook.com/v21.0/")
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
            .create(InstagramGraphApi::class.java)
    }

    val instagramGraphApi: InstagramGraphApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://graph.instagram.com/v21.0/")
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
            .create(InstagramGraphApi::class.java)
    }

    fun buildMetaOAuthUrl(metaAppId: String): String {
        return Uri.parse("https://www.facebook.com/v21.0/dialog/oauth").buildUpon()
            .appendQueryParameter("client_id", metaAppId.trim())
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("response_type", "token")
            .appendQueryParameter(
                "scope",
                "instagram_basic,instagram_content_publish,instagram_manage_insights,pages_show_list,pages_read_engagement"
            )
            .build()
            .toString()
    }
}

package com.sportmap.app.social.api;

import java.util.List;

import com.sportmap.app.social.api.SocialModels.ChallengeView;
import com.sportmap.app.social.api.SocialModels.CommentView;
import com.sportmap.app.social.api.SocialModels.CreateGroupRequest;
import com.sportmap.app.social.api.SocialModels.DemoResult;
import com.sportmap.app.social.api.SocialModels.GroupDetail;
import com.sportmap.app.social.api.SocialModels.GroupSummary;
import com.sportmap.app.social.api.SocialModels.LeaderboardView;
import com.sportmap.app.social.api.SocialModels.PostView;
import com.sportmap.app.social.api.SocialModels.TextRequest;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;

/**
 * 社群 API（工作包 H），對應後端 social/ 資料夾的 Controller。
 * Social API (work package H), matching the controllers in the backend social/ folder.
 */
public interface SocialApi {

    // ----- 動態 / Feed (FeedController) -----

    @GET("api/feed")
    Call<List<PostView>> feed();

    @POST("api/feed")
    Call<PostView> publish(@Body TextRequest body);

    @POST("api/feed/{id}/cheer")
    Call<PostView> cheer(@Path("id") long id);

    @DELETE("api/feed/{id}/cheer")
    Call<PostView> uncheer(@Path("id") long id);

    @GET("api/feed/{id}/comments")
    Call<List<CommentView>> comments(@Path("id") long id);

    @POST("api/feed/{id}/comments")
    Call<List<CommentView>> comment(@Path("id") long id, @Body TextRequest body);

    // ----- 排行榜 / Leaderboard (LeaderboardController)；metric = PLACES、WEEK、MONTH -----

    @GET("api/leaderboard")
    Call<LeaderboardView> leaderboard(@Query("metric") String metric);

    // ----- 揪團 / Group-ups (GroupController) -----

    @GET("api/groups")
    Call<List<GroupSummary>> groups(@Query("sport") String sport);

    @GET("api/groups")
    Call<List<GroupSummary>> groupsOfPack(@Query("pack") String pack);

    @GET("api/groups/{id}")
    Call<GroupDetail> group(@Path("id") long id);

    @POST("api/groups")
    Call<GroupDetail> createGroup(@Body CreateGroupRequest body);

    @POST("api/groups/{id}/join")
    Call<GroupDetail> joinGroup(@Path("id") long id);

    @DELETE("api/groups/{id}/join")
    Call<GroupDetail> leaveGroup(@Path("id") long id);

    @POST("api/groups/{id}/comments")
    Call<GroupDetail> commentGroup(@Path("id") long id, @Body TextRequest body);

    // ----- 團體挑戰 / Challenges (ChallengeController) -----

    @GET("api/challenges")
    Call<List<ChallengeView>> challenges();

    @POST("api/challenges/{id}/join")
    Call<ChallengeView> joinChallenge(@Path("id") long id);

    // ----- 示範用：模擬打卡，讓排行榜即時變化 / Demo: simulate a check-in so the board changes live -----

    @POST("api/demo/activity")
    Call<DemoResult> demoActivity(@Query("verified") boolean verified);

    @POST("api/demo/reset")
    Call<DemoResult> demoReset();

    // ----- 第二輪：好友（FriendController）/ Round 2: friends -----

    @GET("api/friends")
    Call<List<SocialModels.FriendView>> friends();

    @GET("api/friends/search")
    Call<List<SocialModels.PersonView>> searchPeople(@Query("q") String q);

    @GET("api/friends/suggestions")
    Call<List<SocialModels.PersonView>> suggestions();

    @GET("api/friends/requests")
    Call<SocialModels.RequestsView> friendRequests();

    @POST("api/friends/requests")
    Call<SocialModels.RequestsView> sendFriendRequest(@Body SocialModels.SendRequest body);

    @POST("api/friends/requests/{id}/accept")
    Call<SocialModels.RequestsView> acceptFriendRequest(@Path("id") long id);

    @POST("api/friends/requests/{id}/decline")
    Call<SocialModels.RequestsView> declineFriendRequest(@Path("id") long id);

    @DELETE("api/friends/requests/{id}")
    Call<SocialModels.RequestsView> cancelFriendRequest(@Path("id") long id);

    // ----- 徽章（第 4 份的 API）/ Badges (share 4's API) -----

    @GET("api/achievements")
    Call<SocialModels.AchievementsView> myAchievements();

    // 別人的徽章：不公開時回 403 / Someone else's badges; 403 when they are private
    @GET("api/users/{username}/achievements")
    Call<SocialModels.AchievementsView> userAchievements(@Path("username") String username);
}

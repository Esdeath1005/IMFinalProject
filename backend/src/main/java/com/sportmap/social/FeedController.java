package com.sportmap.social;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.sportmap.social.SocialDtos.CommentView;
import com.sportmap.social.SocialDtos.MemberView;
import com.sportmap.social.SocialDtos.PostView;
import com.sportmap.social.SocialDtos.TextRequest;

/**
 * 社群動態 API（畫面 9，功能 #25）。
 * Social feed API (screen 9, feature #25).
 *
 * GET    /api/feed                    動態列表，新的在上面 / posts, newest first
 * POST   /api/feed                    發一則動態 {"body": "..."} / publish a post
 * POST   /api/feed/{id}/cheer         加油（按讚）/ cheer a post
 * DELETE /api/feed/{id}/cheer         取消加油 / remove the cheer
 * GET    /api/feed/{id}/comments      留言列表 / comments of a post
 * POST   /api/feed/{id}/comments      留言 {"body": "..."} / add a comment
 */
@RestController
@RequestMapping("/api/feed")
public class FeedController {

    private final PostRepository postRepository;
    private final PostLikeRepository likeRepository;
    private final CommentRepository commentRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final CurrentMember currentMember;

    public FeedController(PostRepository postRepository, PostLikeRepository likeRepository,
                          CommentRepository commentRepository, GroupMemberRepository groupMemberRepository,
                          CurrentMember currentMember) {
        this.postRepository = postRepository;
        this.likeRepository = likeRepository;
        this.commentRepository = commentRepository;
        this.groupMemberRepository = groupMemberRepository;
        this.currentMember = currentMember;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<PostView> list() {
        Member me = currentMember.get();
        LocalDateTime now = LocalDateTime.now();
        return postRepository.findAllByOrderByCreatedAtDescIdDesc().stream()
                .map(p -> view(p, me, now))
                .toList();
    }

    @PostMapping
    @Transactional
    public PostView publish(@RequestBody TextRequest request) {
        Member me = currentMember.get();
        String body = requireText(request, 500);
        Post post = postRepository.save(new Post(me, "", null, body, "NONE", LocalDateTime.now()));
        return view(post, me, LocalDateTime.now());
    }

    @PostMapping("/{id}/cheer")
    @Transactional
    public PostView cheer(@PathVariable Long id) {
        Member me = currentMember.get();
        Post post = find(id);
        // 已經按過就不重複新增 / Do nothing if already cheered
        if (likeRepository.findByPostAndMember(post, me).isEmpty()) {
            likeRepository.save(new PostLike(post, me));
        }
        return view(post, me, LocalDateTime.now());
    }

    @DeleteMapping("/{id}/cheer")
    @Transactional
    public PostView uncheer(@PathVariable Long id) {
        Member me = currentMember.get();
        Post post = find(id);
        likeRepository.findByPostAndMember(post, me).ifPresent(likeRepository::delete);
        return view(post, me, LocalDateTime.now());
    }

    @GetMapping("/{id}/comments")
    @Transactional(readOnly = true)
    public List<CommentView> comments(@PathVariable Long id) {
        return commentViews(commentRepository.findByPostOrderByCreatedAtAscIdAsc(find(id)));
    }

    @PostMapping("/{id}/comments")
    @Transactional
    public List<CommentView> addComment(@PathVariable Long id, @RequestBody TextRequest request) {
        Post post = find(id);
        commentRepository.save(new Comment(post, null, currentMember.get(), requireText(request, 300), LocalDateTime.now()));
        return commentViews(commentRepository.findByPostOrderByCreatedAtAscIdAsc(post));
    }

    private Post find(Long id) {
        return postRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到這則動態 / Post not found"));
    }

    // 把資料表物件轉成 App 要的格式 / Convert an entity into the JSON shape the app expects
    private PostView view(Post p, Member me, LocalDateTime now) {
        String when = TimeLabels.ago(p.createdAt, now) + (p.note == null || p.note.isBlank() ? "" : " · " + p.note);
        Long groupId = null;
        String groupTitle = null;
        String groupInfo = null;
        if (p.groupUp != null) {
            GroupUp g = p.groupUp;
            groupId = g.id;
            groupTitle = g.title;
            groupInfo = TimeLabels.weekday(g.startAt.toLocalDate()) + " " + g.startAt.toLocalTime() + " · "
                    + g.meetingPoint + "集合 · 已報名 " + groupMemberRepository.countByGroupUp(g) + " / " + g.maxMembers;
        }
        return new PostView(p.id, MemberView.of(p.author), p.action, when, p.body, p.attachment,
                p.badgeName, p.badgeNote, groupId, groupTitle, groupInfo,
                likeRepository.countByPost(p), commentRepository.countByPost(p),
                likeRepository.findByPostAndMember(p, me).isPresent());
    }

    static List<CommentView> commentViews(List<Comment> comments) {
        LocalDateTime now = LocalDateTime.now();
        return comments.stream()
                .map(c -> new CommentView(c.id, MemberView.of(c.author), c.body, TimeLabels.ago(c.createdAt, now)))
                .toList();
    }

    // 檢查文字不是空的、不會太長 / Require non-blank text within the length limit
    static String requireText(TextRequest request, int max) {
        String body = request == null || request.body() == null ? "" : request.body().trim();
        if (body.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "內容不能是空的 / Text must not be empty");
        }
        if (body.length() > max) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "內容太長，最多 " + max + " 字 / Text too long");
        }
        return body;
    }
}

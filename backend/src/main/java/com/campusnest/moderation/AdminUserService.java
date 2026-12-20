package com.campusnest.moderation;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campusnest.auth.AccountStatus;
import com.campusnest.auth.Role;
import com.campusnest.auth.UserAccount;
import com.campusnest.auth.UserAccountRepository;
import com.campusnest.common.error.ApiException;
import com.campusnest.common.web.PageResponse;

/** Administrator actions on user accounts. Only reachable through /api/v1/admin/** (ADMIN role). */
@Service
public class AdminUserService {

    static final int PAGE_SIZE = 20;

    /** How far back refused texts are counted on the users page (B13). */
    static final Duration LANGUAGE_WINDOW = Duration.ofDays(30);

    private final UserAccountRepository users;
    private final LanguageBlockRepository languageBlocks;

    public AdminUserService(UserAccountRepository users, LanguageBlockRepository languageBlocks) {
        this.users = users;
        this.languageBlocks = languageBlocks;
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminUserView> list(Role role, int page) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by(Sort.Direction.DESC, "createdAt"));
        var result = (role == null) ? users.findAll(pageable) : users.findByRole(role, pageable);
        Map<Long, LanguageRecord> language = languageRecords(result.getContent().stream().map(UserAccount::getId).toList());
        return PageResponse.of(result, u -> AdminUserView.from(u, language.get(u.getId())));
    }

    /** Users whose texts were refused for abusive language in the last 30 days, most refusals first. */
    @Transactional(readOnly = true)
    public PageResponse<AdminUserView> flaggedForLanguage(int page) {
        List<Long> ids = languageBlocks.countByUserSince(Instant.now().minus(LANGUAGE_WINDOW)).stream()
                .map(row -> (Long) row[0]).toList();
        int p = Math.max(page, 0);
        List<Long> pageIds = ids.stream().skip((long) p * PAGE_SIZE).limit(PAGE_SIZE).toList();
        Map<Long, UserAccount> byId = users.findAllById(pageIds).stream()
                .collect(Collectors.toMap(UserAccount::getId, Function.identity()));
        Map<Long, LanguageRecord> language = languageRecords(pageIds);
        List<AdminUserView> items = new ArrayList<>();
        for (Long id : pageIds) {
            UserAccount u = byId.get(id);
            if (u != null) {
                items.add(AdminUserView.from(u, language.get(id)));
            }
        }
        int totalPages = (ids.size() + PAGE_SIZE - 1) / PAGE_SIZE;
        return new PageResponse<>(items, p, PAGE_SIZE, ids.size(), totalPages);
    }

    private Map<Long, LanguageRecord> languageRecords(List<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, List<LanguageBlock>> byUser = new LinkedHashMap<>();
        for (LanguageBlock b : languageBlocks.findByUserIdInAndCreatedAtAfterOrderByCreatedAtDesc(userIds,
                Instant.now().minus(LANGUAGE_WINDOW))) {
            byUser.computeIfAbsent(b.getUserId(), k -> new ArrayList<>()).add(b);
        }
        Map<Long, LanguageRecord> out = new LinkedHashMap<>();
        byUser.forEach((id, list) -> out.put(id, new LanguageRecord(list.size(), list.get(0).getCreatedAt(),
                list.stream().map(LanguageBlock::getArea).distinct().toList(),
                list.stream().map(b -> LanguageFilter.mask(b.getTerm())).distinct().limit(5).toList())));
        return out;
    }

    @Transactional
    public AdminUserView suspend(Long userId, String reason) {
        UserAccount user = load(userId);
        // Admins cannot suspend administrators (including themselves), so the platform can't be locked out.
        if (user.getRole() == Role.ADMIN) {
            throw ApiException.conflict("CANNOT_SUSPEND_ADMIN", "Administrator accounts cannot be suspended here.");
        }
        user.suspend(reason);
        return view(user);
    }

    @Transactional
    public AdminUserView reinstate(Long userId) {
        UserAccount user = load(userId);
        user.reinstate();
        return view(user);
    }

    private AdminUserView view(UserAccount user) {
        return AdminUserView.from(user, languageRecords(List.of(user.getId())).get(user.getId()));
    }

    private UserAccount load(Long userId) {
        return users.findById(userId)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found."));
    }

    /**
     * Texts refused for abusive language in the last 30 days: how many, the latest, where they were typed and the
     * matched terms (masked, e.g. "f***"). The refused texts themselves are never stored.
     */
    public record LanguageRecord(int count, Instant lastAt, List<String> areas, List<String> maskedTerms) {
    }

    /** What an admin sees about an account. Phone numbers are left out: admins don't need them here. */
    public record AdminUserView(Long id, String email, String displayName, Role role, AccountStatus status,
            String statusReason, Instant createdAt, Instant lastLoginAt, LanguageRecord language) {

        static AdminUserView from(UserAccount u, LanguageRecord language) {
            return new AdminUserView(u.getId(), u.getEmail(), u.getDisplayName(), u.getRole(), u.getStatus(),
                    u.getStatusReason(), u.getCreatedAt(), u.getLastLoginAt(), language);
        }
    }
}

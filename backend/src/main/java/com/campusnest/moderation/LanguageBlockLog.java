package com.campusnest.moderation;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.campusnest.auth.AppUserPrincipal;

/**
 * Records refused texts for administrators. Runs in its own transaction so the record is kept even though the
 * request that carried the text fails. Anonymous attempts (e.g. a display name at registration) are not recorded.
 */
@Service
public class LanguageBlockLog {

    private final LanguageBlockRepository blocks;

    public LanguageBlockLog(LanguageBlockRepository blocks) {
        this.blocks = blocks;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordForCurrentUser(String area, String term) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AppUserPrincipal me) {
            blocks.save(new LanguageBlock(me.getId(), area, term));
        }
    }
}

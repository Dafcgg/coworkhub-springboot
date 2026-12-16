package com.coworkhub.security;

import com.coworkhub.persistence.entity.UserAccount;
import com.coworkhub.persistence.entity.enums.Role;
import com.coworkhub.persistence.repository.BookingRepository;
import com.coworkhub.persistence.repository.MemberRepository;
import com.coworkhub.persistence.repository.UserAccountRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component("resourceAuthorization")
public class ResourceAuthorization {

    private final BookingRepository bookingRepository;
    private final MemberRepository memberRepository;
    private final UserAccountRepository userAccountRepository;

    public ResourceAuthorization(
            BookingRepository bookingRepository,
            MemberRepository memberRepository,
            UserAccountRepository userAccountRepository) {
        this.bookingRepository = bookingRepository;
        this.memberRepository = memberRepository;
        this.userAccountRepository = userAccountRepository;
    }

    public boolean isMemberOwner(Authentication authentication, Long memberId) {
        return memberId != null && memberId.equals(memberIdFor(authentication));
    }

    public boolean canAccessMemberOrMissing(Authentication authentication, Long memberId) {
        return memberId == null || !memberRepository.existsById(memberId)
                || isMemberOwner(authentication, memberId);
    }

    public boolean canAccessBookingOrMissing(Authentication authentication, Long bookingId) {
        if (bookingId == null) {
            return true;
        }
        return bookingRepository.findById(bookingId)
                .map(booking -> isMemberOwner(authentication, booking.getMember().getId()))
                .orElse(true);
    }

    private Long memberIdFor(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        return userAccountRepository.findByUsername(authentication.getName())
                .filter(account -> account.getRole() == Role.MEMBER)
                .map(UserAccount::getMember)
                .map(member -> member.getId())
                .orElse(null);
    }
}

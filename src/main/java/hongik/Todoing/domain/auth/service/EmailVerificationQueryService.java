package hongik.Todoing.domain.auth.service;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EmailVerificationQueryService {

    private final StringRedisTemplate redisTemplate;

    @Retryable(includes = DataAccessException.class, maxRetries = 2, delay = 200)
    public boolean isVerified(String email) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(EmailVerificationCommandService.VERIFIED_PREFIX + email));
    }
}

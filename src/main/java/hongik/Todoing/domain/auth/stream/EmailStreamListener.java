package hongik.Todoing.domain.auth.stream;

import hongik.Todoing.domain.auth.adaptor.EmailSenderAdaptor;
import hongik.Todoing.infrastructure.config.EmailStreamConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.PendingMessage;
import org.springframework.data.redis.connection.stream.PendingMessages;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.stream.StreamListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class EmailStreamListener implements StreamListener<String, MapRecord<String, String, String>> {

    private final EmailSenderAdaptor emailSenderAdaptor;
    private final StringRedisTemplate redisTemplate;

    @Override
    public void onMessage(MapRecord<String, String, String> message) {
        Map<String, String> value = message.getValue();
        String email = value.get("email");
        String code = value.get("code");

        try {
            emailSenderAdaptor.sendVerificationCode(email, code);
            log.info("[EMAIL_VERIFY] event=SEND_SUCCESS email={}", email);
            redisTemplate.opsForStream()
                    .acknowledge(EmailStreamConfig.STREAM_KEY, EmailStreamConfig.CONSUMER_GROUP, message.getId());
        } catch (Exception e) {
            log.warn("[EMAIL_VERIFY] event=SEND_FAILED email={}", email, e);
            redisTemplate.opsForStream()
                    .acknowledge(EmailStreamConfig.STREAM_KEY, EmailStreamConfig.CONSUMER_GROUP, message.getId());
        }
    }

    @Scheduled(cron = "0 0 0,12 * * *")
    public void sweepAbandonedPending() {
        PendingMessages pending = redisTemplate.opsForStream()
                .pending(EmailStreamConfig.STREAM_KEY, EmailStreamConfig.CONSUMER_GROUP,
                        Range.unbounded(), 1000, Duration.ofMinutes(10));

        if (pending.isEmpty()) {
            return;
        }

        for (PendingMessage message : pending) {
            redisTemplate.opsForStream()
                    .acknowledge(EmailStreamConfig.STREAM_KEY, EmailStreamConfig.CONSUMER_GROUP, message.getId());
            log.warn("[EMAIL_VERIFY] event=PEL_SWEEP_DROPPED id={} idleMs={}",
                    message.getIdAsString(), message.getElapsedTimeSinceLastDelivery().toMillis());
        }
    }
}

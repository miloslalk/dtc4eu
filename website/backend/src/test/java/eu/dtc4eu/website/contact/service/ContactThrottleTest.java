package eu.dtc4eu.website.contact.service;

import eu.dtc4eu.website.common.error.TooManyRequestsException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ContactThrottleTest {

    private Instant now = Instant.parse("2026-12-01T10:00:00Z");
    private final ContactThrottle throttle = new ContactThrottle(new Clock() {
        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    });

    private void send(String address, int times) {
        for (int i = 0; i < times; i++) {
            throttle.acquire(address);
        }
    }

    @Test
    void oneAddressIsCappedWithinTheWindow() {
        send("203.0.113.1", ContactThrottle.MAX_PER_ADDRESS);
        assertThatThrownBy(() -> throttle.acquire("203.0.113.1")).isInstanceOf(TooManyRequestsException.class);
        assertThatCode(() -> throttle.acquire("203.0.113.2")).doesNotThrowAnyException();
    }

    @Test
    void theAddressMayWriteAgainOnceTheWindowHasPassed() {
        send("203.0.113.1", ContactThrottle.MAX_PER_ADDRESS);
        now = now.plus(ContactThrottle.WINDOW).plusSeconds(1);
        assertThatCode(() -> throttle.acquire("203.0.113.1")).doesNotThrowAnyException();
    }

    @Test
    void manyAddressesTogetherHitTheSiteWideCap() {
        for (int i = 0; i < ContactThrottle.MAX_TOTAL; i++) {
            throttle.acquire("198.51.100." + i);
        }
        assertThatThrownBy(() -> throttle.acquire("192.0.2.1")).isInstanceOf(TooManyRequestsException.class);
    }

    @Test
    void refusedAttemptsAreNotCounted() {
        send("203.0.113.1", ContactThrottle.MAX_PER_ADDRESS);
        for (int i = 0; i < 10; i++) {
            assertThatThrownBy(() -> throttle.acquire("203.0.113.1")).isInstanceOf(TooManyRequestsException.class);
        }
        now = now.plus(ContactThrottle.WINDOW).plusSeconds(1);
        send("203.0.113.1", ContactThrottle.MAX_PER_ADDRESS);
    }
}

package com.blog01.greenhouse.ui.chat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.blog01.greenhouse.model.Message;

import org.junit.Test;

/** Which chat bubbles join into one run (tight spacing, a single tail). */
public class MessageGroupingTest {
    private static Message msg(String from, long minute) {
        Message m = new Message();
        m.from = from;
        m.text = "x";
        m.timestamp = minute * 60_000L;
        return m;
    }

    @Test
    public void sameSenderWithinTenMinutesJoins() {
        assertTrue(MessageAdapter.continues(msg("a", 0), msg("a", 9)));
    }

    @Test
    public void pauseOfTenMinutesBreaksTheRun() {
        assertFalse(MessageAdapter.continues(msg("a", 0), msg("a", 10)));
    }

    @Test
    public void otherSenderBreaksTheRun() {
        assertFalse(MessageAdapter.continues(msg("a", 0), msg("b", 1)));
    }

    @Test
    public void firstMessageStartsARun() {
        assertFalse(MessageAdapter.continues(null, msg("a", 0)));
    }

    @Test
    public void photoMessagesGroupLikeText() {
        Message photo = msg("a", 2);
        photo.text = null;
        photo.image = "https://example.com/p.jpg";
        assertTrue(MessageAdapter.continues(msg("a", 0), photo));
    }
}

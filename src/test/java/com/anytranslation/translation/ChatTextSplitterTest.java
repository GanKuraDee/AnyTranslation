package com.anytranslation.translation;

import com.anytranslation.translation.ChatTextSplitter.SplitChat;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ChatTextSplitterTest {
    @Test
    void splitsVanillaPlayerChat() {
        SplitChat s = ChatTextSplitter.split("<Steve> hello everyone");
        assertEquals("<Steve> ", s.prefix());
        assertEquals("hello everyone", s.body());
    }

    @Test
    void splitsHypixelChannelAndRankChat() {
        SplitChat p = ChatTextSplitter.split("Party > [MVP+] Alice: wanna run f7?");
        assertEquals("Party > [MVP+] Alice: ", p.prefix());
        assertEquals("wanna run f7?", p.body());

        SplitChat r = ChatTextSplitter.split("[VIP] Bob: gg wp");
        assertEquals("[VIP] Bob: ", r.prefix());
        assertEquals("gg wp", r.body());
    }

    @Test
    void keepsNormalMessagesIntact() {
        SplitChat s = ChatTextSplitter.split("Note: server will restart soon.");
        assertEquals("", s.prefix());
        assertEquals("Note: server will restart soon.", s.body());
    }
}

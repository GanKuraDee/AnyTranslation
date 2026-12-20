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
    void splitsHypixelGuildRankAndDirectMessages() {
        SplitChat guild = ChatTextSplitter.split("Guild > [MVP+] Alice [GM]: hello guild!");
        assertEquals("Guild > [MVP+] Alice [GM]: ", guild.prefix());
        assertEquals("hello guild!", guild.body());

        SplitChat dm = ChatTextSplitter.split("From [MVP+] Alice: can you warp me?");
        assertEquals("From [MVP+] Alice: ", dm.prefix());
        assertEquals("can you warp me?", dm.body());

        SplitChat multiLine = ChatTextSplitter.split("<Steve> first line\nsecond line");
        assertEquals("<Steve> ", multiLine.prefix());
        assertEquals("first line\nsecond line", multiLine.body());
    }

    @Test
    void splitsHypixelSkyBlockEmblemChat() {
        SplitChat heart = ChatTextSplitter.split("[331] ❤ [VIP+] DashMommy: wait idk how to disable it");
        assertEquals("[331] ❤ [VIP+] DashMommy: ", heart.prefix());
        assertEquals("wait idk how to disable it", heart.body());

        SplitChat star = ChatTextSplitter.split("[220] ✧ [MVP+] Milbela: lowballing 540m");
        assertEquals("[220] ✧ [MVP+] Milbela: ", star.prefix());
        assertEquals("lowballing 540m", star.body());

        SplitChat multiEmblem = ChatTextSplitter.split("[245] ♲ ✧ [MVP++] Alice: selling hyperion");
        assertEquals("[245] ♲ ✧ [MVP++] Alice: ", multiEmblem.prefix());
        assertEquals("selling hyperion", multiEmblem.body());

        SplitChat unrankedLevel = ChatTextSplitter.split("[120] Prtonix: Lowballing 300m visit me");
        assertEquals("[120] Prtonix: ", unrankedLevel.prefix());
        assertEquals("Lowballing 300m visit me", unrankedLevel.body());
    }

    @Test
    void keepsNormalMessagesIntact() {
        SplitChat s = ChatTextSplitter.split("Note: server will restart soon.");
        assertEquals("", s.prefix());
        assertEquals("Note: server will restart soon.", s.body());

        SplitChat bullet = ChatTextSplitter.split("• Note: server will restart soon.");
        assertEquals("", bullet.prefix());
        assertEquals("• Note: server will restart soon.", bullet.body());
    }
}

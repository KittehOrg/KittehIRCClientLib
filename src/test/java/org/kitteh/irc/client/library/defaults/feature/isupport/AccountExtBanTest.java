package org.kitteh.irc.client.library.defaults.feature.isupport;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.defaults.element.isupport.DefaultISupportAccountExtBan;
import org.kitteh.irc.client.library.defaults.element.isupport.DefaultISupportExtBan;
import org.kitteh.irc.client.library.defaults.feature.DefaultServerInfo;
import org.kitteh.irc.client.library.element.ISupportParameter;
import org.kitteh.irc.client.library.exception.KittehServerISupportException;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Tests EXTBAN and ACCOUNTEXTBAN parsing and account ban masks.
 */
public class AccountExtBanTest {
    private final Client client = Mockito.mock(Client.class);

    private DefaultServerInfo serverInfo(String extBan, String accountExtBan) {
        DefaultServerInfo serverInfo = new DefaultServerInfo(this.client);
        if (extBan != null) {
            serverInfo.addISupportParameter(new DefaultISupportExtBan(this.client, ISupportParameter.ExtBan.NAME, extBan));
        }
        if (accountExtBan != null) {
            serverInfo.addISupportParameter(new DefaultISupportAccountExtBan(this.client, ISupportParameter.AccountExtBan.NAME, accountExtBan));
        }
        return serverInfo;
    }

    @Test
    public void testExtBanParsing() {
        DefaultISupportExtBan extBan = new DefaultISupportExtBan(this.client, "EXTBAN", "~,qjncrRa");
        Assertions.assertEquals(Optional.of('~'), extBan.getPrefix());
        Assertions.assertEquals(Set.of('q', 'j', 'n', 'c', 'r', 'R', 'a'), extBan.getTypes());

        DefaultISupportExtBan noPrefix = new DefaultISupportExtBan(this.client, "EXTBAN", ",ABCR");
        Assertions.assertEquals(Optional.empty(), noPrefix.getPrefix(), "Empty prefix should be absent, not throw");
        Assertions.assertEquals(Set.of('A', 'B', 'C', 'R'), noPrefix.getTypes());

        DefaultISupportExtBan noTypes = new DefaultISupportExtBan(this.client, "EXTBAN", "~,");
        Assertions.assertEquals(Optional.of('~'), noTypes.getPrefix());
        Assertions.assertTrue(noTypes.getTypes().isEmpty());

        Assertions.assertThrows(KittehServerISupportException.class, () -> new DefaultISupportExtBan(this.client, "EXTBAN", "~"));
        Assertions.assertThrows(KittehServerISupportException.class, () -> new DefaultISupportExtBan(this.client, "EXTBAN", null));
    }

    @Test
    public void testAccountExtBanParsing() {
        Assertions.assertEquals(List.of("R"), new DefaultISupportAccountExtBan(this.client, "ACCOUNTEXTBAN", "R").getNames());
        Assertions.assertEquals(List.of("a", "account"), new DefaultISupportAccountExtBan(this.client, "ACCOUNTEXTBAN", "a,account").getNames());
        Assertions.assertEquals(List.of("a"), new DefaultISupportAccountExtBan(this.client, "ACCOUNTEXTBAN", ",a,").getNames(), "Empty entries should be skipped");
        Assertions.assertThrows(KittehServerISupportException.class, () -> new DefaultISupportAccountExtBan(this.client, "ACCOUNTEXTBAN", null));
        Assertions.assertThrows(KittehServerISupportException.class, () -> new DefaultISupportAccountExtBan(this.client, "ACCOUNTEXTBAN", ""));
        Assertions.assertThrows(KittehServerISupportException.class, () -> new DefaultISupportAccountExtBan(this.client, "ACCOUNTEXTBAN", ","));
    }

    @Test
    public void testSpecExamples() {
        Assertions.assertEquals(Optional.of("$R:bob"), this.serverInfo("$,ARar", "R").getAccountExtBanMask("bob"));
        Assertions.assertEquals(Optional.of("~a:bob"), this.serverInfo("~,a", "a,account").getAccountExtBanMask("bob"));
    }

    @Test
    public void testNoPrefix() {
        Assertions.assertEquals(Optional.of("R:bob"), this.serverInfo(",ABCR", "R").getAccountExtBanMask("bob"));
    }

    @Test
    public void testMissingParameters() {
        Assertions.assertEquals(Optional.empty(), this.serverInfo(null, null).getAccountExtBanMask("bob"));
        Assertions.assertEquals(Optional.empty(), this.serverInfo("~,a", null).getAccountExtBanMask("bob"));
        Assertions.assertEquals(Optional.empty(), this.serverInfo(null, "a").getAccountExtBanMask("bob"), "ACCOUNTEXTBAN requires EXTBAN");
    }

    @Test
    public void testBadAccount() {
        DefaultServerInfo serverInfo = this.serverInfo("~,a", "a");
        Assertions.assertThrows(IllegalArgumentException.class, () -> serverInfo.getAccountExtBanMask(""));
        Assertions.assertThrows(IllegalArgumentException.class, () -> serverInfo.getAccountExtBanMask("bo b"));
        Assertions.assertThrows(IllegalArgumentException.class, () -> serverInfo.getAccountExtBanMask("bob\r\n"));
        Assertions.assertThrows(IllegalArgumentException.class, () -> serverInfo.getAccountExtBanMask(null));
    }
}

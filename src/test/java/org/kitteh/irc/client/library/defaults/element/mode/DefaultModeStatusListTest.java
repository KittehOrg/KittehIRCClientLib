package org.kitteh.irc.client.library.defaults.element.mode;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.element.mode.ChannelMode;
import org.kitteh.irc.client.library.element.mode.ChannelUserMode;
import org.kitteh.irc.client.library.element.mode.ModeStatusList;
import org.kitteh.irc.client.library.feature.ServerInfo;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;

/**
 * Tests parsing channel mode changes, including modes the client doesn't know.
 */
public class DefaultModeStatusListTest {
    private Client client;
    private final List<String> problems = new ArrayList<>();

    /**
     * Sets up a client with CHANMODES=b,k,l,nt and PREFIX=(ov)@+.
     */
    @BeforeEach
    public void before() {
        this.client = Mockito.mock(Client.class);
        ServerInfo serverInfo = Mockito.mock(ServerInfo.class);
        Mockito.when(this.client.getServerInfo()).thenReturn(serverInfo);
        List<ChannelMode> channelModes = List.of(
                new DefaultChannelMode(this.client, 'b', ChannelMode.Type.A_MASK),
                new DefaultChannelMode(this.client, 'k', ChannelMode.Type.B_PARAMETER_ALWAYS),
                new DefaultChannelMode(this.client, 'l', ChannelMode.Type.C_PARAMETER_ON_SET),
                new DefaultChannelMode(this.client, 'n', ChannelMode.Type.D_PARAMETER_NEVER),
                new DefaultChannelMode(this.client, 't', ChannelMode.Type.D_PARAMETER_NEVER)
        );
        List<ChannelUserMode> channelUserModes = List.of(
                new DefaultChannelUserMode(this.client, 'o', '@'),
                new DefaultChannelUserMode(this.client, 'v', '+')
        );
        Mockito.when(serverInfo.getChannelModes()).thenReturn(channelModes);
        Mockito.when(serverInfo.getChannelUserModes()).thenReturn(channelUserModes);
        Mockito.when(serverInfo.getUserModes()).thenReturn(List.of(new DefaultUserMode(this.client, 'i')));
    }

    private ModeStatusList<ChannelMode> parse(String string) {
        return DefaultModeStatusList.fromChannel(this.client, string, this.problems::add);
    }

    /**
     * Tests known modes of every type, including the older interleaved form.
     */
    @Test
    public void testKnown() {
        Assertions.assertEquals("+ntkl-bl+o key 10 *!*@bad Kitteh", this.parse("+ntkl-bl+o key 10 *!*@bad Kitteh").getAsString());
        Assertions.assertEquals("+ov Kitteh Meow", this.parse("+o Kitteh +v Meow").getAsString());
        Assertions.assertTrue(this.problems.isEmpty());
    }

    /**
     * Tests a known mode missing its parameter.
     */
    @Test
    public void testKnownMissingParameter() {
        IllegalArgumentException e = Assertions.assertThrows(IllegalArgumentException.class, () -> this.parse("+k"));
        Assertions.assertEquals("Missing parameter for mode +k", e.getMessage());
    }

    /**
     * Tests an unknown mode that took no parameter.
     */
    @Test
    public void testUnknownWithoutParameter() {
        Assertions.assertEquals("+o Kitteh", this.parse("+Xo Kitteh").getAsString());
        Assertions.assertEquals(List.of("Skipped unknown mode +X"), this.problems);
    }

    /**
     * Tests unknown modes that each took a parameter, on setting and removal.
     */
    @Test
    public void testUnknownWithParameters() {
        Assertions.assertEquals("+t-b *!*@bad", this.parse("+Xt-Yb foo bar *!*@bad").getAsString());
        Assertions.assertEquals(List.of("Skipped unknown mode +X with parameter foo", "Skipped unknown mode -Y with parameter bar"), this.problems);
    }

    /**
     * Tests unknown modes where only some took parameters: after the first unknown, only modes without a parameter are kept.
     */
    @Test
    public void testUnknownAmbiguous() {
        Assertions.assertEquals("+on-tl Kitteh", this.parse("+oXnbY-tl+lv Kitteh p1 p2 5 Meow").getAsString());
        Assertions.assertEquals(List.of("Skipped +X+b+Y+l+v with parameters [p1, p2, 5, Meow], unable to tell which unknown modes take parameters"), this.problems);
    }

    /**
     * Tests the 324 Ergo sends when CHANMODES doesn't list k or C (here K and C): the flags are still kept.
     */
    @Test
    public void testUnknownAmbiguousFlags() {
        Assertions.assertEquals("+n", this.parse("+KlCn key 5").getAsString());
        Assertions.assertEquals(1, this.problems.size());
    }

    /**
     * Tests an unknown mode with more parameters than it could use, or fewer than the known modes need.
     */
    @Test
    public void testUnknownWrongParameterCount() {
        Assertions.assertEquals("+o Kitteh", this.parse("+oXv Kitteh a b Meow").getAsString());
        Assertions.assertTrue(this.parse("+Xov Kitteh").getAll().isEmpty());
        Assertions.assertEquals(2, this.problems.size());
    }

    /**
     * Tests that the version without a problem reporter still rejects unknown modes.
     */
    @Test
    public void testStrictRejectsUnknown() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> DefaultModeStatusList.fromChannel(this.client, "+Xo foo Kitteh"));
    }

    /**
     * Tests an empty mode string.
     */
    @Test
    public void testEmpty() {
        IllegalArgumentException e = Assertions.assertThrows(IllegalArgumentException.class, () -> this.parse(""));
        Assertions.assertEquals("Mode change does not start with + or -", e.getMessage());
        Assertions.assertThrows(IllegalArgumentException.class, () -> DefaultModeStatusList.fromUser(this.client, ""));
    }

    /**
     * Tests user modes missing from 004, which are parsed as type D.
     */
    @Test
    public void testUnknownUserMode() {
        Assertions.assertEquals("+iZ-w", DefaultModeStatusList.fromUser(this.client, "+iZ-w").getAsString());
    }
}

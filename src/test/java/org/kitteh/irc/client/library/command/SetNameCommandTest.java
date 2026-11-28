package org.kitteh.irc.client.library.command;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.kitteh.irc.client.library.Client;
import org.mockito.Mockito;

/**
 * Tests the SetNameCommand.
 */
public class SetNameCommandTest {
    private static final String NAME = "Bruce Wayne <bruce@wayne.enterprises>";

    /**
     * Tests sending, which doesn't require the setname capability.
     */
    @Test
    public void testValid() {
        Client client = Mockito.mock(Client.class);

        SetNameCommand command = new SetNameCommand(client);
        command.newName(NAME);
        command.execute();

        Mockito.verify(client).sendRawLine("SETNAME :" + NAME);
        Mockito.verify(client, Mockito.never()).getCapabilityManager();
    }

    /**
     * Tests toString including the name.
     */
    @Test
    public void testToString() {
        Client client = Mockito.mock(Client.class);

        SetNameCommand command = new SetNameCommand(client);
        command.newName(NAME);

        Assertions.assertTrue(command.toString().contains(NAME), "toString missing name");
    }

    /**
     * Tests executing without a name.
     */
    @Test
    public void testNoName() {
        Client client = Mockito.mock(Client.class);

        SetNameCommand command = new SetNameCommand(client);
        Assertions.assertThrows(IllegalStateException.class, command::execute);
        command.newName(NAME);
        command.newName(null);
        Assertions.assertThrows(IllegalStateException.class, command::execute);
    }

    /**
     * Tests a name with a line break.
     */
    @Test
    public void testInvalidName() {
        Client client = Mockito.mock(Client.class);

        SetNameCommand command = new SetNameCommand(client);
        Assertions.assertThrows(IllegalArgumentException.class, () -> command.newName("Meow\nQUIT"));
    }
}

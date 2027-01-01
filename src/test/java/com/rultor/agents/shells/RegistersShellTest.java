/*
 * SPDX-FileCopyrightText: Copyright (c) 2009-2026 Yegor Bugayenko
 * SPDX-License-Identifier: MIT
 */
package com.rultor.agents.shells;

import com.jcabi.matchers.XhtmlMatchers;
import com.jcabi.xml.XMLDocument;
import com.rultor.spi.Agent;
import com.rultor.spi.Profile;
import com.rultor.spi.Talk;
import java.net.InetAddress;
import org.cactoos.text.Joined;
import org.hamcrest.MatcherAssert;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.xembly.Directives;

/**
 * Tests for ${@link RegistersShell}.
 *
 * @since 1.0
 */
@SuppressWarnings("PMD.AvoidUsingHardCodedIP")
final class RegistersShellTest {

    /**
     * RegistersShell can register a shell with hostname,
     * saving its resolved IP instead of the hostname.
     *
     * @throws Exception In case of error.
     */
    @Test
    void registersShell() throws Exception {
        final String host = "localhost";
        final int port = 221;
        final String login = "john";
        final Agent agent = new RegistersShell(
            new SshProfile(
                new Profile.Fixed(
                    new XMLDocument(
                        new Joined(
                            " ",
                            "<p><entry key='ssh'>",
                            String.format("<entry key='host'>%s</entry>", host),
                            String.format("<entry key='port'>%d</entry>", port),
                            String.format("<entry key='login'>%s</entry>", login),
                            "</entry></p>"
                        ).asString()
                    )
                ),
                new SshDefaults("127.0.0.1", 22, "rultor", "def-key")
            )
        );
        final Talk talk = new Talk.InFile();
        talk.modify(
            new Directives().xpath("/talk")
                .add("daemon").attr("id", "abcd")
                .add("title").set("something").up()
                .add("script").set("test")
        );
        agent.execute(talk);
        // The expected IP is resolved the same way RegistersShell does it,
        // so the assertion accepts either address family (IPv4 or IPv6,
        // depending on the JVM's java.net.preferIPv6Addresses setting),
        // while still rejecting the raw hostname.
        final String ip = InetAddress.getByName(host).getHostAddress();
        MatcherAssert.assertThat(
            "All data should be saved to shell",
            talk.read(),
            XhtmlMatchers.hasXPaths(
                String.format("/talk/shell[@id='abcd']/host[.='%s']", ip),
                String.format("/talk/shell[@id='abcd']/port[.='%d']", port),
                String.format("/talk/shell[@id='abcd']/login[.='%s']", login),
                "/talk/shell[@id='abcd']/key[.='def-key']"
            )
        );
    }

    /**
     * RegistersShell throws when the host name cannot be resolved.
     *
     * @throws Exception In case of error.
     */
    @Test
    void throwsOnUnresolvableHost() throws Exception {
        final Agent agent = new RegistersShell(
            new SshProfile(
                new Profile.Fixed(
                    new XMLDocument(
                        new Joined(
                            " ",
                            "<p><entry key='ssh'>",
                            "<entry key='host'>unresolvable.invalid</entry>",
                            "<entry key='port'>22</entry>",
                            "<entry key='login'>john</entry>",
                            "</entry></p>"
                        ).asString()
                    )
                ),
                new SshDefaults("127.0.0.1", 22, "rultor", "def-key")
            )
        );
        final Talk talk = new Talk.InFile();
        talk.modify(
            new Directives().xpath("/talk")
                .add("daemon").attr("id", "abcd")
                .add("title").set("something").up()
                .add("script").set("test")
        );
        Assertions.assertThrows(
            java.net.UnknownHostException.class,
            () -> agent.execute(talk)
        );
    }

    /**
     * RegistersShell can register shell by IP.
     *
     * @throws Exception In case of error.
     */
    @Test
    void registerShellWithIP() throws Exception {
        final String host = "192.168.5.49";
        final int port = 221;
        final String login = "john";
        final Agent agent = new RegistersShell(
            new SshProfile(
                new Profile.Fixed(
                    new XMLDocument(
                        new Joined(
                            " ",
                            "<p><entry key='ssh'>",
                            String.format("<entry key='host'>%s</entry>", host),
                            String.format("<entry key='port'>%d</entry>", port),
                            String.format("<entry key='login'>%s</entry>", login),
                            "</entry></p>"
                        ).asString()
                    )
                ),
                new SshDefaults("127.0.0.1", 22, "rultor", "def-key")
            )
        );
        final Talk talk = new Talk.InFile();
        talk.modify(
            new Directives().xpath("/talk")
                .add("daemon").attr("id", "abcd")
                .add("title").set("something").up()
                .add("script").set("test")
        );
        agent.execute(talk);
        MatcherAssert.assertThat(
            "Shell should be registered by IP",
            talk.read(),
            XhtmlMatchers.hasXPaths(
                String.format("/talk/shell[@id='abcd']/host[.='%s']", host),
                String.format("/talk/shell[@id='abcd']/port[.='%d']", port),
                String.format("/talk/shell[@id='abcd']/login[.='%s']", login)
            )
        );
    }

    /**
     * RegistersShell can handle broken profile.
     *
     * @throws Exception In case of error.
     */
    @Test
    void handlesBrokenProfileGracefully() throws Exception {
        final Profile profile = Mockito.mock(Profile.class);
        Mockito.doThrow(new Profile.ConfigException("")).when(profile).read();
        final Agent agent = new RegistersShell(profile);
        final Talk talk = new Talk.InFile();
        Assertions.assertDoesNotThrow(
            () -> agent.execute(talk)
        );
    }
}

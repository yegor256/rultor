/*
 * SPDX-FileCopyrightText: Copyright (c) 2009-2026 Yegor Bugayenko
 * SPDX-License-Identifier: MIT
 */
package com.rultor.agents.req;

import com.jcabi.immutable.Array;
import com.jcabi.log.VerboseProcess;
import com.jcabi.matchers.XhtmlMatchers;
import com.jcabi.xml.XMLDocument;
import com.rultor.spi.Agent;
import com.rultor.spi.Profile;
import com.rultor.spi.Talk;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.logging.Level;
import org.apache.commons.io.FileUtils;
import org.cactoos.text.Joined;
import org.cactoos.text.UncheckedText;
import org.hamcrest.Matcher;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.xembly.Directives;

/**
 * Tests for {@link StartsRequest}.
 *
 * @since 1.3
 */
final class StartsRequestTest {

    /**
     * Default head_branch value.
     */
    private static final String HEAD_BRANCH = "main";

    /**
     * StartsRequest can start a request.
     *
     * @throws Exception In case of error.
     */
    @Test
    void startsRequest() throws Exception {
        final Agent agent = new StartsRequest(new Profile.Fixed());
        final Talk talk = new Talk.InFile();
        talk.modify(
            new Directives().xpath("/talk")
                .add("request").attr("id", "abcd")
                .add("author").set("yegor256").up()
                .add("type").set("merge").up()
                .add("args")
                .add("arg").attr("name", "hey").set("hello (#dude)!").up()
                .add("arg").attr("name", "heyhey").set("(xyz)")
        );
        agent.execute(talk);
        MatcherAssert.assertThat(
            "Talk should create daemon and script",
            talk.read(),
            XhtmlMatchers.hasXPaths(
                "/talk/daemon[@id='abcd' and script]",
                "/talk/daemon/title",
                "//script[contains(.,\"hey='hello (#dude)!'\")]",
                "//script[contains(.,\"heyhey='(xyz)'\")]",
                "//script[contains(.,'--env=author=yegor256')]",
                "//script[contains(.,'--env=hey=hello (#dude)!')]"
            )
        );
    }

    /**
     * StartsRequest can start a request.
     *
     * @param temp Temporary folder for talk
     * @param jobtemp Temporary folder for job
     * @throws Exception In case of error.
     */
    @Test
    void startsDeployRequest(
        @TempDir final Path temp,
        @TempDir final Path jobtemp
    ) throws Exception {
        final File repo = this.repo(temp);
        final Agent agent = new StartsRequest(
            new Profile.Fixed(
                new XMLDocument(
                    new Joined(
                        " ",
                        "<p><entry key='deploy'>",
                        "<entry key='script'>echo HEY</entry>",
                        "<entry key='env'>",
                        "<entry key='MAVEN_OPTS'>-Xmx2g -Xms1g</entry>",
                        "</entry></entry></p>"
                    ).asString()
                )
            )
        );
        final Talk talk = new Talk.InFile();
        talk.modify(
            new Directives().xpath("/talk")
                .add("request").attr("id", "abcd")
                .add("author").set("yegor256").up()
                .add("type").set("deploy").up()
                .add("args")
                .add("arg").attr("name", "head").set(repo.toString()).up()
                .add("arg").attr("name", "head_branch")
                .set(StartsRequestTest.HEAD_BRANCH)
                .up()
        );
        agent.execute(talk);
        talk.modify(
            new Directives().xpath("/talk/daemon/script").set(
                new Joined(
                    System.lineSeparator(),
                    talk.read().xpath("/talk/daemon/script/text()").get(0),
                    "cd ..; cat entry.sh; cat script.sh"
                ).asString()
            )
        );
        MatcherAssert.assertThat(
            "Exec run should contain run commands",
            this.exec(talk, jobtemp),
            Matchers.allOf(
                new Array<Matcher<? super String>>().with(
                    Matchers.containsString(
                        String.format("image=yegor256/rultor-image%n")
                    )
                ).with(
                    Matchers.containsString(
                        String.format(
                            "container=%s%n",
                            Talk.TEST_NAME
                        )
                    )
                ).with(
                    Matchers.containsString(
                        String.format("Cloning into 'repo'...%n")
                    )
                ).with(Matchers.containsString(String.format("docker_when_possible%n")))
                    .with(Matchers.containsString("load average is "))
                    .with(Matchers.containsString("low enough to run a"))
                    .with(Matchers.containsString("DOCKER-2: -t")).with(
                        Matchers.containsString(
                            "DOCKER-6: --env=MAVEN_OPTS=-Xmx2g -Xms1g"
                        )
                    )
                    .with(Matchers.containsString("useradd"))
            )
        );
    }

    /**
     * StartsRequest can start a release request.
     *
     * @param temp Temporary folder for talk
     * @param jobtemp Temporary folder for job
     * @throws Exception In case of error.
     */
    @Test
    void startsReleaseRequest(
        @TempDir final Path temp,
        @TempDir final Path jobtemp
    ) throws Exception {
        final File repo = this.repo(temp);
        final Agent agent = new StartsRequest(
            new Profile.Fixed(
                new XMLDocument(
                    new Joined(
                        "",
                        "<p><entry key='release'><entry key='script'>",
                        "echo HEY</entry></entry>",
                        "<entry key='docker'><entry key='image'>a/b</entry>",
                        "</entry></p>"
                    ).asString()
                )
            )
        );
        final Talk talk = new Talk.InFile();
        talk.modify(
            new Directives().xpath("/talk")
                .add("request").attr("id", "a8b9c0")
                .add("author").set("yegor256").up()
                .add("type").set("release").up()
                .add("args")
                .add("arg").attr("name", "head").set(repo.toString()).up()
                .add("arg").attr("name", "head_branch")
                .set(StartsRequestTest.HEAD_BRANCH).up()
                .add("arg").attr("name", "tag").set("1.0-beta").up()
        );
        agent.execute(talk);
        MatcherAssert.assertThat(
            "Release cmds are included in script",
            this.exec(talk, jobtemp),
            Matchers.containsString("echo HEY")
        );
    }

    /**
     * StartsRequest can start a merge request.
     *
     * @param temp Temporary folder for talk
     * @param jobtemp Temporary folder for job
     * @throws Exception In case of error.
     */
    @Test
    void startsMergeRequest(
        @TempDir final Path temp,
        @TempDir final Path jobtemp
    ) throws Exception {
        final File repo = this.repo(temp);
        final Agent agent = new StartsRequest(
            new Profile.Fixed(
                new XMLDocument(
                    new Joined(
                        "",
                        "<p><entry key='merge'><entry key='script'>",
                        "echo \"some('.env');\"</entry></entry></p>"
                    ).asString()
                )
            )
        );
        final Talk talk = new Talk.InFile();
        talk.modify(
            new Directives().xpath("/talk")
                .add("request").attr("id", "a1b2c3")
                .add("author").set("yegor256").up()
                .add("type").set("merge").up()
                .add("args")
                .add("arg").attr("name", "head").set(repo.toString()).up()
                .add("arg").attr("name", "head_branch")
                .set(StartsRequestTest.HEAD_BRANCH).up()
                .add("arg").attr("name", "fork").set(repo.toString()).up()
                .add("arg").attr("name", "fork_branch").set("frk").up()
                .add("arg").attr("name", "pull_title").set("the \"title").up()
        );
        agent.execute(talk);
        MatcherAssert.assertThat(
            "Merge cmds are included in run",
            this.exec(talk, jobtemp),
            Matchers.containsString("echo \"some('\\''\\'\\'''\\''.env'\\''\\'\\'''\\'');\"")
        );
    }

    /**
     * StartsRequest can not start a merge request.
     *
     * @param temp Temporary folder for talk
     * @param jobtemp Temporary folder for job
     * @throws Exception In case of error.
     */
    @Test
    void startsMergeRequestIfEmpty(
        @TempDir final Path temp,
        @TempDir final Path jobtemp
    ) throws Exception {
        final File repo = this.repo(temp);
        final Agent agent = new StartsRequest(
            new Profile.Fixed(
                new XMLDocument("<p></p>"),
                "test/test",
                StartsRequestTest.HEAD_BRANCH
            )
        );
        final Talk talk = new Talk.InFile();
        talk.modify(
            new Directives().xpath("/talk")
                .add("request").attr("id", "a1b2c3")
                .add("author").set("yegor256").up()
                .add("type").set("merge").up()
                .add("args")
                .add("arg").attr("name", "head").set(repo.toString()).up()
                .add("arg").attr("name", "head_branch")
                .set(StartsRequestTest.HEAD_BRANCH).up()
                .add("arg").attr("name", "fork").set(repo.toString()).up()
                .add("arg").attr("name", "fork_branch").set("frk").up()
                .add("arg").attr("name", "pull_title").set("the \"title").up()
        );
        agent.execute(talk);
        MatcherAssert.assertThat(
            "Warning message is displayed about missing merge section",
            this.execQuietly(talk, jobtemp),
            Matchers.containsString(
                String.format(
                    "There is no '%s' section in .rultor.yml for branch %s",
                    "merge",
                    StartsRequestTest.HEAD_BRANCH
                )
            )
        );
    }

    /**
     * StartsRequest can run release with dockerfile.
     *
     * @param temp Temporary folder for talk
     * @param jobtemp Temporary folder for job
     * @throws Exception In case of error.
     */
    @Test
    void runsReleaseWithDockerfile(
        @TempDir final Path temp,
        @TempDir final Path jobtemp
    ) throws Exception {
        final File repo = this.repo(temp);
        final File dir = temp.toFile();
        FileUtils.write(
            new File(dir, "Dockerfile"),
            "FROM yegor256/rultor",
            StandardCharsets.UTF_8
        );
        final Agent agent = new StartsRequest(
            new Profile.Fixed(
                new XMLDocument(
                    new Joined(
                        "",
                        "<p><entry key='release'><entry key='script'>",
                        "echo HEY</entry></entry><entry key='docker'>",
                        String.format("<entry key='directory'>%s</entry>", dir),
                        "</entry></p>"
                    ).asString()
                )
            )
        );
        final Talk talk = new Talk.InFile();
        talk.modify(
            new Directives().xpath("/talk")
                .add("request").attr("id", "a8b9c0")
                .add("author").set("yegor256").up()
                .add("type").set("release").up()
                .add("args")
                .add("arg").attr("name", "head").set(repo.toString()).up()
                .add("arg").attr("name", "head_branch")
                .set(StartsRequestTest.HEAD_BRANCH).up()
                .add("arg").attr("name", "tag").set("1.0-beta").up()
        );
        agent.execute(talk);
        MatcherAssert.assertThat(
            "Docker should be run if possible",
            this.execQuietly(talk, jobtemp),
            Matchers.allOf(
                new Array<Matcher<? super String>>().with(
                    Matchers.containsString(
                        String.format(
                            "directory=%s", dir
                        )
                    )
                )
                .with(Matchers.containsString("docker_when_possible"))
                .with(Matchers.containsString("enough to run a new Docker"))
                .with(Matchers.containsString("echo HEY"))
            )
        );
    }

    /**
     * StartsRequest can take decryption instructions into account.
     *
     * @throws Exception In case of error.
     */
    @Test
    void decryptsAssets() throws Exception {
        final Agent agent = new StartsRequest(
            new Profile.Fixed(
                new XMLDocument(
                    new Joined(
                        "",
                        "<p><entry key='decrypt'><entry key='a.txt'>",
                        "a.txt.asc</entry></entry><entry key='deploy'/></p>"
                    ).asString()
                )
            )
        );
        final Talk talk = new Talk.InFile();
        talk.modify(
            new Directives().xpath("/talk")
                .add("request").attr("id", "ff89")
                .add("author").set("yegor256").up()
                .add("type").set("deploy").up().add("args")
        );
        agent.execute(talk);
        MatcherAssert.assertThat(
            "Decrypt should be in cmds",
            talk.read(),
            XhtmlMatchers.hasXPath(
                "//script[contains(.,'--decrypt')]"
            )
        );
    }

    /**
     * StartsRequest exports env values double-quoted, so the shell that
     * runs the script expands references like $REF inside them.
     *
     * @throws Exception In case of error.
     */
    @Test
    void exportsEnvWithRefsForShellExpansion() throws Exception {
        final Agent agent = new StartsRequest(
            new Profile.Fixed(
                new XMLDocument(
                    new Joined(
                        "",
                        "<p><entry key='deploy'><entry key='script'>",
                        "echo HEY</entry><entry key='env'>",
                        "<entry key='PATH'>",
                        "$GOPATH/bin:/usr/local/go/bin:/bin:$PATH</entry>",
                        "</entry></entry></p>"
                    ).asString()
                )
            )
        );
        final Talk talk = new Talk.InFile();
        talk.modify(
            new Directives().xpath("/talk")
                .add("request").attr("id", "abcd")
                .add("author").set("yegor256").up()
                .add("type").set("deploy").up()
                .add("args")
        );
        agent.execute(talk);
        MatcherAssert.assertThat(
            "Env value with refs should be double-quoted, not single-quoted",
            talk.read().xpath("//script/text()").get(0),
            Matchers.allOf(
                Matchers.containsString(
                    "export PATH=\"$GOPATH/bin:/usr/local/go/bin:/bin:$PATH\""
                ),
                Matchers.not(
                    Matchers.containsString("export 'PATH=$GOPATH")
                )
            )
        );
    }

    /**
     * StartsRequest passes only env values without references to
     * {@code docker run}, so reference-bearing assignments expand in the
     * container against its original values instead of the literal ones
     * injected by docker.
     *
     * @throws Exception In case of error.
     */
    @Test
    void dropsReferenceEnvsFromDockerVars() throws Exception {
        final Agent agent = new StartsRequest(
            new Profile.Fixed(
                new XMLDocument(
                    new Joined(
                        "",
                        "<p><entry key='deploy'><entry key='script'>",
                        "echo HEY</entry></entry>",
                        "<entry key='env'>",
                        "<entry key='FOO'>1</entry>",
                        "<entry key='PATH'>",
                        "$GOPATH/bin:/usr/local/go/bin:/bin:$PATH</entry>",
                        "</entry></p>"
                    ).asString()
                )
            )
        );
        final Talk talk = new Talk.InFile();
        talk.modify(
            new Directives().xpath("/talk")
                .add("request").attr("id", "abcd")
                .add("author").set("yegor256").up()
                .add("type").set("deploy").up()
                .add("args")
        );
        agent.execute(talk);
        MatcherAssert.assertThat(
            "Literal env reaches docker run, reference-bearing env does not",
            talk.read().xpath("//script/text()").get(0),
            Matchers.allOf(
                Matchers.containsString("--env=FOO=1"),
                Matchers.not(
                    Matchers.containsString("--env=PATH=")
                )
            )
        );
    }

    /**
     * StartsRequest escapes the whole export argument when the name is not
     * a valid shell identifier, so it stays a literal, exactly like before.
     *
     * @throws Exception In case of error.
     */
    @Test
    void escapesEnvNamesThatAreNotIdentifiers() throws Exception {
        final Agent agent = new StartsRequest(
            new Profile.Fixed(
                new XMLDocument(
                    new Joined(
                        "",
                        "<p><entry key='deploy'><entry key='script'>",
                        "echo HEY</entry><entry key='env'>",
                        "<entry key='BAD NAME'>v</entry>",
                        "</entry></entry></p>"
                    ).asString()
                )
            )
        );
        final Talk talk = new Talk.InFile();
        talk.modify(
            new Directives().xpath("/talk")
                .add("request").attr("id", "abcd")
                .add("author").set("yegor256").up()
                .add("type").set("deploy").up()
                .add("args")
        );
        agent.execute(talk);
        MatcherAssert.assertThat(
            "Export with a non-identifier name stays escaped as a whole",
            talk.read().xpath("//script/text()").get(0),
            Matchers.allOf(
                Matchers.containsString("export '\\''BAD NAME=v'\\'''"),
                Matchers.not(
                    Matchers.containsString("export BAD NAME=")
                )
            )
        );
    }

    /**
     * StartsRequest expands the PATH example from the issue in the
     * container: with {@code as_root=true} the export reads the original
     * image PATH, because docker does not inject the literal configured
     * value anymore.
     *
     * @param temp Temporary folder for talk
     * @param jobtemp Temporary folder for job
     * @throws Exception In case of error.
     */
    @Test
    void expandsPathRefsAgainstOriginalContainerEnv(
        @TempDir final Path temp,
        @TempDir final Path jobtemp
    ) throws Exception {
        final File repo = this.repo(temp);
        final Agent agent = new StartsRequest(
            new Profile.Fixed(
                new XMLDocument(
                    new Joined(
                        "",
                        "<p><entry key='docker'>",
                        "<entry key='as_root'>true</entry></entry>",
                        "<entry key='env'><entry key='PATH'>",
                        "$GOPATH/bin:/usr/local/go/bin:/bin:$PATH</entry>",
                        "</entry><entry key='deploy'>",
                        "<entry key='script'>echo \"FINAL-PATH: $PATH\"</entry></entry></p>"
                    ).asString()
                )
            )
        );
        final Talk talk = new Talk.InFile();
        talk.modify(
            new Directives().xpath("/talk")
                .add("request").attr("id", "abcd")
                .add("author").set("yegor256").up()
                .add("type").set("deploy").up()
                .add("args")
                .add("arg").attr("name", "head").set(repo.toString()).up()
                .add("arg").attr("name", "head_branch")
                .set(StartsRequestTest.HEAD_BRANCH)
                .up()
        );
        agent.execute(talk);
        talk.modify(
            new Directives().xpath("/talk/daemon/script").set(
                new Joined(
                    System.lineSeparator(),
                    talk.read().xpath("/talk/daemon/script/text()").get(0),
                    "cd ..",
                    "export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin",
                    "export GOPATH=/go",
                    "while IFS= read -r line; do export \"${line%%=*}\"=\"${line#*=}\"; done < denvs.txt",
                    "mkdir -p rhome/repo",
                    "sed \"s|/home/r|$PWD/rhome|g\" script.sh > rscript.sh",
                    "bash rscript.sh"
                ).asString()
            )
        );
        MatcherAssert.assertThat(
            "PATH should expand against the original container value",
            this.exec(talk, jobtemp),
            Matchers.allOf(
                Matchers.containsString(
                    "FINAL-PATH: /go/bin:/usr/local/go/bin:/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin"
                ),
                Matchers.not(
                    Matchers.containsString("DOCKER-ENV: PATH=")
                )
            )
        );
    }

    /**
     * StartsRequest exports dollar expressions that are not variable
     * references literally: command substitutions and positional
     * parameters in env values stay text, while backticks stay neutralized.
     *
     * @param temp Temporary folder for talk
     * @param jobtemp Temporary folder for job
     * @throws Exception In case of error.
     */
    @Test
    void exportsNonReferenceDollarsLiterally(
        @TempDir final Path temp,
        @TempDir final Path jobtemp
    ) throws Exception {
        final File repo = this.repo(temp);
        final Agent agent = new StartsRequest(
            new Profile.Fixed(
                new XMLDocument(
                    new Joined(
                        "",
                        "<p><entry key='deploy'><entry key='script'>",
                        "echo \"CMD=[${CMD}] TAG=[${TAG}] TICK=[${TICK}]\"",
                        "</entry><entry key='env'>",
                        "<entry key='CMD'>$(echo HACKED)</entry>",
                        "<entry key='TAG'>v$1x</entry>",
                        "<entry key='TICK'>q`t`w</entry>",
                        "</entry></entry></p>"
                    ).asString()
                )
            )
        );
        final Talk talk = new Talk.InFile();
        talk.modify(
            new Directives().xpath("/talk")
                .add("request").attr("id", "abcd")
                .add("author").set("yegor256").up()
                .add("type").set("deploy").up()
                .add("args")
                .add("arg").attr("name", "head").set(repo.toString()).up()
                .add("arg").attr("name", "head_branch")
                .set(StartsRequestTest.HEAD_BRANCH)
                .up()
        );
        agent.execute(talk);
        talk.modify(
            new Directives().xpath("/talk/daemon/script").set(
                new Joined(
                    System.lineSeparator(),
                    talk.read().xpath("/talk/daemon/script/text()").get(0),
                    "cd ..",
                    "mkdir -p rhome/repo",
                    "sed \"s|/home/r|$PWD/rhome|g\" script.sh > rscript.sh",
                    "bash rscript.sh"
                ).asString()
            )
        );
        MatcherAssert.assertThat(
            "Non-reference dollar expressions should stay literal",
            this.exec(talk, jobtemp),
            Matchers.allOf(
                Matchers.containsString("CMD=[$(echo HACKED)]"),
                Matchers.containsString("TAG=[v$1x]"),
                Matchers.containsString("TICK=[q`t`w]"),
                Matchers.not(
                    Matchers.containsString("CMD=[HACKED]")
                )
            )
        );
    }

    /**
     * StartsRequest keeps supported braced references like {@code ${REF}}
     * expandable by the shell in the container.
     *
     * @param temp Temporary folder for talk
     * @param jobtemp Temporary folder for job
     * @throws Exception In case of error.
     */
    @Test
    void expandsBracedRefsInContainer(
        @TempDir final Path temp,
        @TempDir final Path jobtemp
    ) throws Exception {
        final File repo = this.repo(temp);
        final Agent agent = new StartsRequest(
            new Profile.Fixed(
                new XMLDocument(
                    new Joined(
                        "",
                        "<p><entry key='deploy'><entry key='script'>",
                        "echo \"BIN=[${BIN}]\"</entry>",
                        "<entry key='env'><entry key='BIN'>",
                        "${GOPATH}/bin</entry></entry></entry></p>"
                    ).asString()
                )
            )
        );
        final Talk talk = new Talk.InFile();
        talk.modify(
            new Directives().xpath("/talk")
                .add("request").attr("id", "abcd")
                .add("author").set("yegor256").up()
                .add("type").set("deploy").up()
                .add("args")
                .add("arg").attr("name", "head").set(repo.toString()).up()
                .add("arg").attr("name", "head_branch")
                .set(StartsRequestTest.HEAD_BRANCH)
                .up()
        );
        agent.execute(talk);
        talk.modify(
            new Directives().xpath("/talk/daemon/script").set(
                new Joined(
                    System.lineSeparator(),
                    talk.read().xpath("/talk/daemon/script/text()").get(0),
                    "cd ..",
                    "export GOPATH=/go",
                    "mkdir -p rhome/repo",
                    "sed \"s|/home/r|$PWD/rhome|g\" script.sh > rscript.sh",
                    "bash rscript.sh"
                ).asString()
            )
        );
        MatcherAssert.assertThat(
            "Braced reference should stay expandable in the container",
            this.exec(talk, jobtemp),
            Matchers.containsString("BIN=[/go/bin]")
        );
    }

    /**
     * StartsRequest can start a request.
     *
     * @param temp Temporary folder for talk
     * @param jobtemp Temporary folder for job
     * @throws Exception In case of error.
     * @since 1.37
     */
    @Test
    void runsAsRootIfRequested(
        @TempDir final Path temp,
        @TempDir final Path jobtemp
    ) throws Exception {
        final File repo = this.repo(temp);
        final Agent agent = new StartsRequest(
            new Profile.Fixed(
                new XMLDocument(
                    new Joined(
                        "",
                        "<p><entry key='docker'>",
                        "<entry key='as_root'>true</entry></entry>",
                        "<entry key='deploy'>",
                        "<entry key='script'>echo BOOM</entry></entry></p>"
                    ).asString()
                )
            )
        );
        final Talk talk = new Talk.InFile();
        talk.modify(
            new Directives().xpath("/talk")
                .add("request").attr("id", "abcd")
                .add("author").set("yegor256").up()
                .add("type").set("deploy").up()
                .add("args")
                .add("arg").attr("name", "head").set(repo.toString()).up()
                .add("arg").attr("name", "head_branch")
                .set(StartsRequestTest.HEAD_BRANCH)
                .up()
        );
        agent.execute(talk);
        talk.modify(
            new Directives().xpath("/talk/daemon/script").set(
                new Joined(
                    System.lineSeparator(),
                    talk.read().xpath("/talk/daemon/script/text()").get(0),
                    "cd ..; cat entry.sh"
                ).asString()
            )
        );
        MatcherAssert.assertThat(
            "New user should not be created",
            this.exec(talk, jobtemp),
            Matchers.not(Matchers.containsString("useradd"))
        );
    }

    private String exec(final Talk talk, final Path wdir) throws IOException {
        return this.process(talk, wdir).stdout();
    }

    private String execQuietly(
        final Talk talk,
        final Path wdir
    ) throws IOException {
        return this.process(talk, wdir).stdoutQuietly();
    }

    private VerboseProcess process(
        final Talk talk,
        final Path wdir
    ) throws IOException {
        return new VerboseProcess(
            new ProcessBuilder().command(
                "/bin/bash", "-c",
                new UncheckedText(
                    new Joined(
                        System.lineSeparator(),
                        "set -x",
                        "set -e",
                        "set -o pipefail",
                        "function docker {",
                        "  local a",
                        "  for a in \"$@\"; do",
                        "    if [[ \"$a\" == --env=* ]]; then",
                        "      echo \"DOCKER-ENV: ${a#--env=}\"",
                        "      printf '%s\\n' \"${a#--env=}\" >> denvs.txt",
                        "    fi",
                        "  done",
                        "  for (( i=1; i<=$#; i++ )); do",
                        "    echo \"DOCKER-$i: ${!i}\"",
                        "  done",
                        "}",
                        "function sudo {",
                        "  for (( i=1; i<=$#; i++ )); do ",
                        "    echo \"SUDO-$i: ${!i}\"",
                        "  done",
                        "} ",
                        talk.read().xpath("//script/text()").get(0)
                    )
                ).asString()
            ).directory(wdir.toFile()).redirectErrorStream(true),
            Level.WARNING, Level.WARNING
        );
    }

    private File repo(final Path temp) {
        final File repo = temp.toFile();
        try (
            VerboseProcess process = new VerboseProcess(
                new ProcessBuilder().command(
                    "/bin/bash",
                    "-c",
                    new UncheckedText(
                        new Joined(
                            ";",
                            "set -ex -o pipefail",
                            "git init .",
                            "git config user.email test@rultor.com",
                            "git config user.name test",
                            String.format(
                                "git checkout -b %s",
                                StartsRequestTest.HEAD_BRANCH
                            ),
                            "echo 'hello, world!' > hello.txt",
                            "git add .",
                            "git -c commit.gpgsign=false commit --no-verify -am 'first file'",
                            "git checkout -b frk",
                            "echo 'good bye!' > hello.txt",
                            "git -c commit.gpgsign=false commit --no-verify -am 'modified file'",
                            String.format(
                                "git checkout %s",
                                StartsRequestTest.HEAD_BRANCH
                            ),
                            "git config receive.denyCurrentBranch ignore"
                        )
                    ).asString()
                ).directory(repo)
            )
        ) {
            process.stdout();
        }
        return repo;
    }
}

/*
 * SPDX-FileCopyrightText: Copyright (c) 2009-2026 Yegor Bugayenko
 * SPDX-License-Identifier: MIT
 */
package com.rultor.agents.github.qtn;

import com.jcabi.aspects.Immutable;
import com.jcabi.github.Comment;
import com.jcabi.github.Repo;
import com.jcabi.xml.XML;
import com.rultor.agents.github.Answer;
import com.rultor.agents.github.Question;
import com.rultor.agents.github.Req;
import com.rultor.spi.Profile;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.ResourceBundle;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import org.cactoos.iterable.Filtered;
import org.cactoos.iterable.Mapped;
import org.cactoos.text.Joined;

/**
 * Question asked by one of them.
 *
 * @since 1.3
 */
@Immutable
@ToString
@EqualsAndHashCode(of = { "profile", "xpath", "origin" })
public final class QnAskedBy implements Question {

    /**
     * Message bundle.
     */
    private static final ResourceBundle PHRASES =
        ResourceBundle.getBundle("phrases");

    /**
     * Profile.
     */
    private final transient Profile profile;

    /**
     * XPath.
     */
    private final transient String xpath;

    /**
     * Original question.
     */
    private final transient Question origin;

    /**
     * Ctor.
     *
     * @param prof Profile
     * @param path XPath in profile with a list of logins
     * @param qtn Original question
     */
    public QnAskedBy(final Profile prof, final String path,
        final Question qtn) {
        this.profile = prof;
        this.xpath = path;
        this.origin = qtn;
    }

    @Override
    public Req understand(final Comment.Smart comment,
        final URI home) throws IOException {
        final Req req;
        final Collection<String> logins = this.commanders(
            comment.issue().repo()
        );
        if (logins.isEmpty() || logins.contains(comment.author().login())) {
            req = this.origin.understand(comment, home);
        } else {
            new Answer(comment).post(
                false,
                String.format(
                    QnAskedBy.PHRASES.getString("QnAskedBy.denied"),
                    QnAskedBy.commandersAsDelimitedList(
                        logins,
                        comment.issue().repo().github().users().self().login()
                    )
                )
            );
            req = Req.EMPTY;
        }
        return req;
    }

    /**
     * Renders the logins for the denied message: the bot is excluded
     * first and only then the remaining logins are deduplicated, so the
     * authorization never sees a shortened collection.
     * @param logins Logins allowed to command
     * @param excluded Login of the bot to exclude
     * @return Delimited list of @mentions
     */
    private static String commandersAsDelimitedList(final Collection<String> logins,
        final String excluded) {
        final Collection<String> unique = new LinkedHashSet<>(0);
        for (final String login : new Filtered<>(
            name -> !excluded.equals(name), logins
        )) {
            if (unique.stream()
                .noneMatch(name -> name.equalsIgnoreCase(login))) {
                unique.add(login);
            }
        }
        return new Joined(
            ", ",
            new Mapped<>(
                input -> String.format("@%s", input),
                unique
            )
        ).toString();
    }

    /**
     * Every login allowed to command, in its original letter case and
     * without deduplication, so {@code contains()} checks the same
     * collection the profile configures.
     * @param repo Repo
     * @return All commander logins, possibly duplicated
     * @throws IOException If fails
     */
    private Collection<String> commanders(final Repo repo) throws IOException {
        final XML xml = this.profile.read();
        final Collection<String> all = new ArrayList<>(0);
        all.addAll(new Crew(repo).names());
        all.addAll(xml.xpath(this.xpath));
        all.addAll(xml.xpath("/p/entry[@key='architect']/item/text()"));
        return all;
    }
}

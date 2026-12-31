# SPDX-FileCopyrightText: Copyright (c) 2009-2026 Yegor Bugayenko
# SPDX-License-Identifier: MIT

FROM ubuntu:26.04
MAINTAINER Armin Braun <me@obrown.io>
LABEL Description="This is the image holding the Rultor build runner infrastructure."

# Basics
RUN apt-get update && apt-get install -y --no-install-recommends \
    bsdextrautils=2.41.3-3ubuntu2 locales=2.43-2ubuntu2 \
    openssh-server=1:10.2p1-2ubuntu3 && rm -rf /var/lib/apt/lists/*

# UTF-8 locale
RUN locale-gen en_US en_US.UTF-8
RUN dpkg-reconfigure locales
ENV LC_ALL en_US.UTF-8
ENV LANG en_US.UTF-8
ENV LANGUAGE en_US.UTF-8

# SSHD
RUN mkdir -p /var/run/sshd && \
    chmod 0755 /var/run/sshd
RUN mkdir -p /root/.ssh && ssh-keygen -f /root/.ssh/id_rsa -N ''
RUN cat /root/.ssh/id_rsa.pub >> /root/.ssh/authorized_keys && chmod 600 \
    /root/.ssh/authorized_keys
EXPOSE 22
CMD ["/usr/sbin/sshd", "-D"]

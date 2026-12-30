FROM ruby:3.3-bookworm

WORKDIR /usr/app

# Copy only the gemspec, Gemfile and library source. Gateway scans this
# directory for Ruby classes, so test/ and examples/ are deliberately left out
# of the runtime image.
COPY loyalty-rewards-engine.gemspec Gemfile ./
COPY lib ./lib

RUN apt-get update && apt-get install -y --no-install-recommends ca-certificates curl \
 && curl -fsSL grft.dev/get/gg | sh && dpkg -i gg.deb && rm gg.deb \
 && bundle install \
 && apt-get clean && rm -rf /var/lib/apt/lists/*

# Point Hypertube at the MRI shared library inside the image.
ENV HYPERTUBE_RUBY_RUNTIME_PATH=/usr/local/lib/libruby.so

# Graftcode Gateway serves WebSocket (/ws) and HTTP (Vision, MCP, /status) on this port.
EXPOSE 80

CMD ["gg", ".", "--runtime", "ruby"]

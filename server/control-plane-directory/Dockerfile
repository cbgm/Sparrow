# Operator-only image for the independent Sparrow Directory and phone verifier.
FROM python:3.12-slim
WORKDIR /app
COPY requirements.txt /app/requirements.txt
RUN pip install --no-cache-dir -r /app/requirements.txt
COPY directory_service.py directory_admin_cli.py phone_verifier.py /app/
COPY coolify-entrypoint.sh /app/coolify-entrypoint.sh
RUN chmod 0555 /app/coolify-entrypoint.sh \
    && useradd --uid 10001 --home /nonexistent --no-create-home --shell /usr/sbin/nologin directory \
    && mkdir -p /state /phone /directory-state \
    && chown -R 10001:10001 /state /phone /directory-state
USER 10001:10001
ENTRYPOINT ["/app/coolify-entrypoint.sh"]
CMD ["serve", "--key-file", "/state/signing.pem", "--database", "/state/directory.sqlite", "--public-host", "0.0.0.0"]

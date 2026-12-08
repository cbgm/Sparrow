# One-shot PUBLIC Control Plane registration client and the vouch signer (control_plane_vouches.py). This is NOT
# the central Directory Server. No admin credentials and no key generation are present.
FROM python:3.12-slim
RUN pip install --no-cache-dir cryptography==46.0.4
WORKDIR /app
COPY control_plane_directory_client.py control_plane_directory_registration.py control_plane_vouches.py ./
# "vouch add|remove|list" in a terminal of the running vouch signer changes the vouches without a redeployment.
RUN printf '#!/bin/sh\nexec python -u /app/control_plane_vouches.py "$@"\n' > /usr/local/bin/vouch \
    && chmod 755 /usr/local/bin/vouch
ENTRYPOINT ["python", "-u", "/app/control_plane_directory_registration.py"]

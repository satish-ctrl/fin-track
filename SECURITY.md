# Security Policy

## Reporting a security issue

If you find a security issue in FinTrack, please let me know so I can fix it. You can open an issue in this repository, or contact me on LinkedIn: https://www.linkedin.com/in/satish-chand250

Please include a short description of the problem and the steps to reproduce it. If the issue involves a real secret or someone's data, please contact me on LinkedIn instead of posting details publicly.

## Secrets and configuration

Secrets such as database passwords, the JWT secret, mail passwords and API keys must be supplied through environment variables (see the README for the variable names) and must never be committed to this repository. Local configuration files should stay out of Git.

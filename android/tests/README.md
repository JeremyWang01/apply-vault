# Autofill regression tests

`autofill-tests.html` loads the production `../assets/autofill.js` and runs deterministic login-form
fixtures in a real browser DOM. Fake credentials only; it makes no network requests.

Run from this directory on macOS (Google Chrome installed):

```bash
./run-tests.sh
```

The runner uses headless Chrome with a throwaway profile and virtual time. It checks that the page
ends with `AUTOFILL TESTS PASSED` and exits non-zero otherwise. `?only=iframe` or `?from=...` can
narrow a debug run.

Coverage includes label-only forms with renamed ids/classes, ARIA/placeholder labels, shadow DOM,
same-origin iframes, late inserted and modal forms, a legitimate Sign in control, email-only and
password-only steps, frameworks clearing a field once, no-overwrite, signup/reset/newsletter/OTP
negatives, ambiguous forms, show-password `type=text`, HKU's blur-to-uppercase behaviour, the
UC Application `autocomplete="new-password"` quirk, UCL's B2C `name@company.com` email placeholder,
late-bound Sign in handlers after a retry cooldown, multiple login-method choices not being guessed,
the UCLA-shaped Application ID + City of Birth form, and a still-loading document not being reported
as "not found".

These fixtures are deliberately about semantic signals. A form whose inputs have no label,
placeholder, ARIA name, autocomplete attribute, nearby label text, or login context is supposed to
be left alone rather than guessed. Live-school results are kept separately in
`../LOGIN-TEST.md`.

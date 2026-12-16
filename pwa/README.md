# iPlay Web Companion

This directory is a small installable Progressive Web App (PWA), not a port of
the iPlay Android media player. It provides release, source, and privacy links.
Its page shell is cached for offline viewing after the first successful load;
the Android APK, GitHub pages, and media streams remain online resources.

The PWA has no build step or external runtime dependencies. Serve this directory
over HTTPS (for example, as `/iPlay/pwa/` on GitHub Pages) or through localhost
for development. Browser installation is platform-dependent:

- Android browsers may offer an install prompt.
- On iPhone/iPad, use Safari's Share → Add to Home Screen.
- On Windows, use a supported browser's install-this-site option.

These are browser-installed web shortcuts with an offline page shell; they are
not native iOS or Windows applications, and they do not play local media.

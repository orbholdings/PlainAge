# PlainAge Pilot for WordPress and WooCommerce

Experimental integration for staging. Requires PHP 8.1+, OpenSSL, HTTPS, a root-domain WordPress installation, pretty permalinks and a browser that can launch Android intents. Install the ZIP through Plugins → Add New → Upload Plugin. Activation alone does not enable demo proofs or restrict any purchases.

## Try the distributed preview APK

On an isolated test site, set these constants once in wp-config.php before WordPress loads. Never change a production environment to staging just to enable a demo.

    define('WP_ENVIRONMENT_TYPE','staging');
    define('PLAINAGE_DEMO',true);
    define('PLAINAGE_THRESHOLD',18);

Add a Shortcode block containing `[plainage]` to a test page. Exclude that page, /plainage/*, cart and checkout from caching and redirects. Avoid logging request bodies. Open the page in your default Android browser. Tap Check with PlainAge, then Open PlainAge. Use a matching fictional pass. The session lasts ten minutes. A declined or missing proof gives no access. A shortcode displays the button or result only. It does not hide posts or media.

## Optional checkout trial

Set `define('PLAINAGE_WOO',true);` and tag test products with the product tag slug `plainage`. The threshold is site-wide. Add the shortcode above the Cart block if using blocks. The classic cart also shows the button automatically. The plugin registers classic checkout validation and Store API cart error hooks. Test both flows, guest and logged-in, including expiry, failed validation and untagged orders. Alternate checkout paths and payment gateways need separate validation. Do not use this preview to restrict real sales.

## Custom build

For an independent pilot define PLAINAGE_ISSUER as the PEM public key string of the trusted issuer. For locally compiled test builds on staging replace demo-public.pem in a private plugin copy with site/local-demo.pem. Never copy private keys into a plugin. Do not trust keys embedded in a demo app.

The plugin stores random challenge and approval cookies and server transients, plus spent key hashes for replay protection, removed after seven days by daily WP-Cron. It stores no ID images or birth dates. The site still sees ordinary browser metadata. No live WordPress or checkout test has been performed.

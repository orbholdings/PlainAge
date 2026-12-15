<?php
/**
 * Plugin Name: PlainAge Pilot
 * Description: Experimental Android age-pass integration. Use [plainage] on an uncached HTTPS page. No production assurance.
 * Version: 0.2.0
 * Requires PHP: 8.1
 * License: GPL-2.0-or-later
 */
namespace PlainAge;
defined('ABSPATH') || exit;
require_once __DIR__.'/verify.php';

function threshold(): int {
    return defined('PLAINAGE_THRESHOLD') && in_array(PLAINAGE_THRESHOLD,[16,18,21],true) ? PLAINAGE_THRESHOLD : 18;
}
function issuer(): string {
    if (defined('PLAINAGE_ISSUER')) return trim((string)PLAINAGE_ISSUER);
    if (defined('PLAINAGE_DEMO') && PLAINAGE_DEMO===true && wp_get_environment_type()!=='production')
        return trim(file_get_contents(__DIR__.'/demo-public.pem'));
    return '';
}
function origin(): string { return rtrim(home_url('/'),'/'); }
function ready(): bool {
    return is_ssl() && preg_match('~^https://[a-z0-9.-]+\.[a-z]+$~D',origin()) && extension_loaded('openssl') &&
        issuer()!=='' && openssl_pkey_get_public(issuer())!==false;
}
function token(): string { return encoded(random_bytes(32)); }
function cookie(string $name, string $token, int $ttl): void {
    setcookie('__Host-pa'.$name,$token,['expires'=>time()+$ttl,'path'=>'/','httponly'=>true,'secure'=>true,'samesite'=>'Lax']);
}
function index(string $name): string {
    $value=$_COOKIE['__Host-pa'.$name]??'';
    return 'pa_'.$name.'_'.hash('sha256',is_string($value)?$value:'');
}
function policy(): string {return hash('sha256',origin().'|'.threshold().'|'.issuer());}
function eligible(): bool { return ready() && get_transient(index('ok'))===policy(); }
function button(): string {
    if (!ready()) return '<p>PlainAge pilot disabled. Check HTTPS and issuer configuration.</p>';
    if (eligible()) return '<p>PlainAge pilot check passed for '.threshold().'+.</p>';
    $start=home_url('/plainage/start');
    return '<p>Experimental check · '.threshold().'+</p><a class="button" href="'.esc_url($start).'">Check with PlainAge</a>';
}
add_shortcode('plainage',__NAMESPACE__.'\\button');
add_action('template_redirect',function(){
    $path=parse_url($_SERVER['REQUEST_URI']??'',PHP_URL_PATH);
    if (!in_array($path,['/plainage/start','/plainage/return','/plainage/verify'],true)) return;
    nocache_headers();
    if (!ready()) wp_die('PlainAge unavailable.','',['response'=>403]);
    $script=base64_encode(random_bytes(16));
    header("Content-Security-Policy: default-src 'none'; script-src 'nonce-$script'; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'");
    header('Referrer-Policy: no-referrer');
    header('Content-Type: text/html; charset=utf-8');
    if ($path==='/plainage/verify') {
        if ($_SERVER['REQUEST_METHOD']!=='POST'||($_SERVER['HTTP_ORIGIN']??'')!==origin()) wp_send_json(['eligible'=>false],403);
        $id=index('challenge');
        $session=get_transient($id);
        delete_transient($id);
        $valid=false;
        if ($session && $session[1]===policy() && $session[2]>time()) {
            $key=proof(file_get_contents('php://input',false,null,0,801),origin(),threshold(),$session[0],issuer());
            if ($key && add_option('pa_used_'.$key,time()+604800,'',false)) {
                $ok=token();
                $valid=set_transient('pa_ok_'.hash('sha256',$ok),policy(),600);
                if ($valid) cookie('ok',$ok,600);
            }
        }
        wp_send_json(['eligible'=>(bool)$valid]);
    }
    echo '<!doctype html><meta name="viewport" content="width=device-width,initial-scale=1"><title>PlainAge</title><h1>PlainAge pilot</h1>';
    if ($path==='/plainage/start') {
        $id=token();$nonce=token();
        set_transient('pa_challenge_'.hash('sha256',$id),[$nonce,policy(),time()+120],120);
        cookie('challenge',$id,120);
        $url='intent://check/'.parse_url(origin(),PHP_URL_HOST).'/'.threshold().'/'.$nonce.'#Intent;scheme=plainage;package=uk.co.plainage.preview;end';
        echo '<p>Test only. Requires the Android app. No identity assurance.</p><a href="'.esc_attr($url).'">Open PlainAge for '.threshold().'+</a>';
    } else {
        echo '<p id="pa">Checking…</p><script nonce="'.esc_attr($script).'">';
        echo <<<'JS'
const proof=location.hash.slice(1);
history.replaceState(null,'','/plainage/return');
fetch('/plainage/verify',{method:'POST',body:proof}).then(r=>r.json()).then(x=>{
document.getElementById('pa').textContent=x.eligible?'Pilot passed for ten minutes.':'No valid proof. Please start again.';
}).catch(()=>document.getElementById('pa').textContent='Check unavailable.');
JS;
        echo '</script><a href="'.esc_url(function_exists('wc_get_cart_url')?wc_get_cart_url():home_url('/')).'">Return to site</a>';
    }
    exit;
},0);
register_activation_hook(__FILE__,function(){
    if (!wp_next_scheduled('plainage_cleanup')) wp_schedule_event(time(),'daily','plainage_cleanup');
});
register_deactivation_hook(__FILE__,function(){wp_clear_scheduled_hook('plainage_cleanup');});
add_action('plainage_cleanup',function(){
    global $wpdb;
    $wpdb->query($wpdb->prepare("DELETE FROM {$wpdb->options} WHERE option_name LIKE %s AND CAST(option_value AS UNSIGNED)<%d",$wpdb->esc_like('pa_used_').'%',time()));
});
function restricted($cart): bool {
    if (!defined('PLAINAGE_WOO') || PLAINAGE_WOO!==true || !$cart) return false;
    foreach ($cart->get_cart() as $item)
        if (has_term('plainage','product_tag',$item['product_id'])) return true;
    return false;
}
add_action('woocommerce_before_cart',function(){if (restricted(WC()->cart)) echo button();});
add_action('woocommerce_after_checkout_validation',function($fields,$errors){
    if (restricted(WC()->cart) && !eligible()) $errors->add('plainage','Complete the PlainAge pilot check on the cart page.');
},10,2);
add_action('woocommerce_store_api_cart_errors',function($errors,$cart){
    if (restricted($cart) && !eligible()) $errors->add('plainage','Complete the PlainAge pilot check at '.home_url('/plainage/start'));
},10,2);

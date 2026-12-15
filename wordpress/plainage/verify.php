<?php
namespace PlainAge;

function encoded(string $s): string {
    return rtrim(strtr(base64_encode($s), '+/', '-_'), '=');
}
function decoded(string $s): string {
    return base64_decode(strtr($s, '-_', '+/'), true) ?: '';
}
// Return a one-use key hash only after validating both signatures.
function proof(string $raw, string $origin, int $age, string $nonce, string $issuer): ?string {
    if (!extension_loaded('openssl') || strlen($raw)>800 ||
        !preg_match('~^PA0\.(16|18|21)\.[0-9]{5}\.[\w-]{122}\.[\w-]{88,100}\.[\w-]{88,100}$~D', $raw)) return null;
    $x=explode('.', $raw);
    [, $a, $expiry, $pub, $cert, $sig]=$x;
    if ((int)$a!==$age || $expiry*86400<=time() || $expiry*86400>time()+604800) return null;
    $claim=implode('.',array_slice($x,0,4));
    if (openssl_verify($claim,decoded($cert),$issuer,OPENSSL_ALGO_SHA256)!==1) return null;
    $der=decoded($pub);
    $key=openssl_pkey_get_public("-----BEGIN PUBLIC KEY-----\n".chunk_split(base64_encode($der),64,"\n")."-----END PUBLIC KEY-----\n");
    if (!$key || encoded($der)!==$pub || (openssl_pkey_get_details($key)['ec']['curve_name']??'')!=='prime256v1') return null;
    $msg=$claim.'.'.$cert.'|'.$origin.'|'.$nonce;
    return openssl_verify($msg,decoded($sig),$key,OPENSSL_ALGO_SHA256)===1 ? hash('sha256',$der) : null;
}

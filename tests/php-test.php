<?php
require __DIR__.'/../wordpress/plainage/verify.php';
$issuer=file_get_contents(__DIR__.'/../site/local-demo.pem');
$origin='https://demo.example.org';
[, $p,$n]=$argv;
foreach ([[$p,$origin,18,$n,true],[$p,$origin,21,$n,false],[$p,$origin,18,'wrong',false],[$p,'https://other.example.org',18,$n,false],['wrong',$origin,18,$n,false]] as [$raw,$site,$a,$nonce,$expected]){
    if ((PlainAge\proof($raw,$site,$a,$nonce,$issuer)!==null)!==$expected) throw new Exception('PHP verification failed');
}

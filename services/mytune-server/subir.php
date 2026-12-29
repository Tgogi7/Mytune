<?php
// Mytune's upload endpoint (see SERVIDOR-DEBIAN.md).
// The contract the app expects: the file in the field "file", and the link as
// the whole answer, plain text and nothing else.
//
// Change musica.tudominio.com below to YOUR hostname.
$max = 20 * 1024 * 1024; // 20 MB per image: more than any sticker
$f = $_FILES['file'] ?? null;
if (!$f || $f['error'] !== UPLOAD_ERR_OK || $f['size'] > $max || !is_uploaded_file($f['tmp_name'])) {
    http_response_code(400); exit;
}
// Only pictures, by the name the app gives them: always sticker.webp or sticker.gif
$ext = strtolower(pathinfo($f['name'], PATHINFO_EXTENSION));
if (!in_array($ext, ['webp', 'gif', 'png', 'jpg', 'jpeg'], true)) {
    http_response_code(400); exit;
}
// A name nobody can guess (the way 0x0.st does it).
$nombre = bin2hex(random_bytes(10)) . '.' . $ext;
$mover = '/var/www/subida/i/' . $nombre;
if (!move_uploaded_file($f['tmp_name'], $mover)) { http_response_code(500); exit; }
header('Content-Type: text/plain; charset=utf-8');
echo 'https://musica.tudominio.com/i/' . $nombre;

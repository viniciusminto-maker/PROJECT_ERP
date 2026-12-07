// Metro: os pesos do reconhecimento facial (.bin) e o face-api.js (como .txt) vão no app como arquivos (assets),
// lidos uma vez e entregues à WebView do motor de rosto — o mesmo face-api do app 2.x, para os descritores baterem
// com os rostos já cadastrados no servidor.
const { getDefaultConfig } = require('expo/metro-config');

const config = getDefaultConfig(__dirname);
config.resolver.assetExts.push('bin', 'txt');

module.exports = config;

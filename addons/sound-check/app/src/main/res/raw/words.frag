// The finished picture: the water, scaled up, and the words over it at full size.
precision highp float;
varying vec2 vUv;
uniform sampler2D uWater, uWords, uBefore;
uniform float uBlend;

void main() {
    vec2 at = vec2(vUv.x, 1. - vUv.y);
    float ink = mix(texture2D(uBefore, at).a, texture2D(uWords, at).a, uBlend);
    gl_FragColor = vec4(mix(texture2D(uWater, vUv).rgb, vec3(.90, .94, .98), ink), 1.);
}

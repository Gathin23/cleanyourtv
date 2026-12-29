// One triangle over the whole target.
attribute vec2 aAt;
varying vec2 vUv;
void main() {
    vUv = aAt * .5 + .5;
    gl_Position = vec4(aAt, 0., 1.);
}

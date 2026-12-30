// Still black water at night, seen from one unit above it. The water is a real plane: every pixel below the horizon
// is a point on it, its ripples tilt it, and what it shows is the sky, the drop and the words in that tilted mirror.
precision highp float;
varying vec2 vUv;

const float FOCAL = 1., DEPTH = 3.889, HORIZON = .58;   // Light.java and Page.java hold the same three
const vec3 GOLD = vec3(1., .66, .30), MOON = vec3(.50, .80, 1.);

uniform float uAspect, uPixel;     // width over height; the height of one pixel
uniform float uPhase[5];           // where each slow swell is
uniform float uNight;              // 1 as usual, near 0 in the dark
uniform vec4 uDrop;                // x, height, tail, light
uniform vec4 uRing[4];             // x, z, age, strength
uniform vec3 uTint[4];
uniform vec4 uCrown[14];           // the foot and the tip of each thread, on the screen
uniform vec4 uFlash;               // where on the screen, flash, light of the crown
uniform vec4 uArrow;               // left, right, up, down
uniform vec3 uPool;                // x, z, strength
uniform sampler2D uWords;
uniform float uMirror;

float segment(vec2 p, vec2 a, vec2 b, out float along) {
    vec2 d = b - a;
    along = clamp(dot(p - a, d) / max(dot(d, d), 1e-7), 0., 1.);
    return length(p - a - d * along);
}

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453);
}

// The sky in one direction: p is where that direction meets the screen.
vec3 sky(vec2 p) {
    float up = max(p.y, 0.);
    float middle = exp(-p.x * p.x * 1.1);
    vec3 c = mix(vec3(.0024, .0066, .0150), vec3(.0003, .0006, .0021), 1. - exp(-up * 6.));
    c += vec3(.006, .022, .040) * exp(-up * 15.) * (.12 + .88 * middle);
    return c;
}

// The thin bright band where the sky meets the water.
vec3 band(vec2 p) {
    float middle = exp(-p.x * p.x * 2.2);
    return vec3(.027, .042, .054) * exp(-max(p.y, 0.) * 75.) * middle;
}

// Where in the sky water tilted this much looks. Past the horizon it looks up again: soft rounds off that turn.
vec2 mirrored(vec3 v, vec3 n, float soft) {
    vec3 r = reflect(v, n);
    return vec2(r.x, sqrt(r.y * r.y + soft)) / max(r.z, .05) * FOCAL;
}

// How far a point is from a thread of the crown, which leaves the water steeply and leans outward as it goes.
float thread(vec2 p, vec4 e, out float a) {
    vec2 d = e.zw - e.xy;
    a = clamp(dot(p - e.xy, d) / max(dot(d, d), 1e-7), 0., 1.);
    vec2 off;
    for (int i = 0; i < 3; i++) {                      // from the chord to the nearest place on the curve
        vec2 way = vec2(d.x * (.35 + 1.3 * a), d.y);
        off = p - e.xy - vec2(d.x * a * (.35 + .65 * a), d.y * a);
        if (i < 2) a = clamp(a + dot(off, way) / max(dot(way, way), 1e-7), 0., 1.);
    }
    return length(off);
}

float stars(vec2 p) {
    vec2 cell = floor(p * 19.), in_ = fract(p * 19.) - .5;
    float h = hash(cell), much = hash(cell + 3.);
    vec2 off = (vec2(hash(cell + 7.), hash(cell + 19.)) - .5) * .8;
    float d = length(in_ - off) / 19.;
    much *= much * much;
    return step(.74, h) * (.05 + .75 * much) * exp(-d * d / (uPixel * uPixel * (.7 + .8 * much))) * smoothstep(.02, .30, p.y);
}

float chevron(vec2 p, vec2 at, vec2 way) {
    vec2 q = (p - at) / vec2(1., .62);
    q = vec2(dot(q, way), abs(dot(q, vec2(-way.y, way.x))));
    float along;
    float d = segment(q, vec2(.030, 0.), vec2(-.020, .056), along);
    return exp(-d * d / .000028) + .10 * exp(-d * 30.);
}

void main() {
    vec2 p = vec2((vUv.x - .5) * uAspect, vUv.y - HORIZON);
    vec3 eye = vec3(p, FOCAL);
    vec3 c;
    vec2 tilt = vec2(0.);

    vec2 drop = vec2(uDrop.x, uDrop.y - 1.) * FOCAL / DEPTH;
    if (p.y > -.0004) {
        c = sky(p) + band(p) + stars(p) * vec3(.55, .68, .85) * uNight;
        c *= mix(.30, 1., uNight);
    } else {
        float t = 1. / -p.y;
        vec2 w = vec2(p.x, FOCAL) * t;                 // the point on the water
        float grain = uPixel * t * t * FOCAL;          // how much of the water one pixel covers, front to back

        // Slow swell: five long waves, each fading out before it gets finer than the pixels.
        vec4 k;
        k = vec4(.9, 1.7, .012, 0.);  tilt += k.xy * k.z * cos(dot(w, k.xy) + uPhase[0]) * exp(-grain * 3.0);
        k = vec4(-2.1, 2.8, .009, 0.); tilt += k.xy * k.z * cos(dot(w, k.xy) + uPhase[1]) * exp(-grain * 5.0);
        k = vec4(4.2, 4.6, .0045, 0.); tilt += k.xy * k.z * cos(dot(w, k.xy) + uPhase[2]) * exp(-grain * 9.0);
        k = vec4(-6.4, 7.1, .0026, 0.); tilt += k.xy * k.z * cos(dot(w, k.xy) + uPhase[3]) * exp(-grain * 14.);
        k = vec4(3.1, 13., .0013, 0.); tilt += k.xy * k.z * cos(dot(w, k.xy) + uPhase[4]) * exp(-grain * 20.);

        vec2 swell = tilt;
        vec3 light = vec3(0.);
        for (int i = 0; i < 4; i++) {
            vec4 e = uRing[i];
            if (e.w <= 0.) continue;
            vec2 d = w - e.xy;
            float r = length(d) + 1e-4;
            float front = 1.18 * pow(e.z, .82);        // the ring runs out fast, then slower
            float s = r - front;
            float wide = .055 + .085 * e.z;
            wide *= s < 0. ? 3.1 : 1.;                 // finer ripples follow inside the first
            float body = exp(-s * s / (wide * wide * 2.2));
            float fine = 17. / (1. + .9 * e.z);        // crests, fewer to the unit as the ring ages
            float blur = exp(-pow(fine * grain * abs(d.y / r) * .55, 2.));
            float fade = e.w * exp(-e.z * 1.15) * (1. - smoothstep(2.4, 3.4, e.z));
            float wave = cos(s * fine);
            tilt += d / r * sin(s * fine) * body * blur * fade * .50;
            float crest = mix(.30, pow(max(wave, 0.), 8.), blur) * body;
            // The far side of a ring faces the eye and shines; the near side turns away.
            float facing = .62 + .38 * d.y / r;
            light += uTint[i] * fade * (crest * facing * 1.25 + .060 * exp(-r * r / (.10 + front * front * .55)));
        }

        vec3 n = normalize(vec3(-tilt.x, 1., -tilt.y));
        vec3 v = normalize(eye);
        vec3 r = reflect(v, n);
        r.y = abs(r.y);
        r.z = max(r.z, .05);
        vec2 ringed = tilt - swell;
        vec2 m = mirrored(v, n, min(dot(ringed, ringed) * 1.5, .03));
        float shine = .05 + .95 * pow(1. - max(dot(-v, n), 0.), 4.);
        // The band is so thin that a ring would bend it into scribbles: only the swell moves it.
        c = (sky(m) + band(mirrored(v, normalize(vec3(-swell.x, 1., -swell.y)), 0.))) * shine * mix(.30, 1., uNight) * 1.25;
        if (uMirror > .01 && p.y > -.24) {
            // The name, smeared a little up and down as water does; far less bent than the sky, to stay a name.
            vec2 calm = vec2(p.x, -p.y) + (m - vec2(p.x, -p.y)) * vec2(.55, .30);
            float ink = 0.;
            for (int i = 0; i < 5; i++) {
                float y = calm.y + (float(i) - 2.) * (.0016 + .030 * -p.y);
                ink += texture2D(uWords, vec2(calm.x / uAspect + .5, 1. - y - HORIZON)).a;
            }
            c += vec3(.30, .48, .66) * ink * uMirror * exp(p.y * 11.) * smoothstep(-.24, -.16, p.y) * .10;
        }

        // The drop in the mirror, drawn out by the swell into a path of light.
        vec3 to = vec3(uDrop.x, uDrop.y, DEPTH) - vec3(w.x, 0., w.y);
        vec3 off = to - r * max(dot(to, r), 0.);
        float far = dot(off, off);
        c += GOLD * uDrop.w * (.0042 / (far + .0032) * .42 + .030 / (far + .22) * .16);

        vec2 q = w - uPool.xy;
        c += GOLD * uPool.z * (.055 * exp(-dot(q, q) * 2.6) + .10 * exp(-dot(q, q) * 14.));
        c += light;
    }

    // The falling drop itself, with its thin tail.
    float along;
    float d = segment(p, drop, drop + vec2(0., uDrop.z), along);
    float thin = mix(.0088, .0010, pow(along, .42));
    float lit = (1. - along) * (1. - along);
    c += uDrop.w * (mix(vec3(1., .93, .80), GOLD, along) * 2.6 * (1. - smoothstep(thin * .45, thin + uPixel * 1.6, d)) * lit
            + GOLD * (.000105 / (d * d + .00016) * lit) * .75);

    // The strike: a flash, and a crown of threads with a bead on each.
    vec2 f = p - uFlash.xy;
    if (uFlash.z + uFlash.w > .002) {
        vec2 flat_ = f / vec2(1., .40);
        c += (GOLD + .25) * uFlash.z * (.0011 / (dot(flat_, flat_) + .0011) + .00016 / (dot(f, f) + .00016));
        if (abs(f.x) < .26 && f.y > -.13 && f.y < .17) {
            float threads = 0., beads = 0.;
            vec2 below = vec2(p.x + tilt.x * .02, 2. * uFlash.y - p.y);
            for (int i = 0; i < 14; i++) {
                vec4 e = uCrown[i];
                float a;
                float s = thread(p, e, a);
                float slim = .0021 - .0012 * a;
                threads += exp(-s * s / (slim * slim)) * (.35 + .65 * a);
                vec2 b = p - e.zw;
                float bead = .0000045 + .0000085 * fract(float(i) * .618);
                beads += exp(-dot(b, b) / bead) + .11 * exp(-dot(b, b) / .00007);
                s = thread(below, e, a);
                slim = .0021 - .0012 * a;
                threads += .16 * exp(-s * s / (slim * slim * 3.));
            }
            c += uFlash.w * (GOLD * threads * .55 + vec3(1., .86, .62) * beads * 1.5);
        }
    }

    // Arrows of light lying on the water, moved a little by it.
    if (dot(uArrow, vec4(1.)) > .001) {
        vec2 a = p + tilt * .045;
        float s = chevron(a, vec2(-.665, -.2571), vec2(-1., 0.)) * uArrow.x
                + chevron(a, vec2(.665, -.2571), vec2(1., 0.)) * uArrow.y
                + chevron(a, vec2(0., -.110), vec2(0., 1.)) * uArrow.z
                + chevron(a, vec2(0., -.385), vec2(0., -1.)) * uArrow.w;
        c += MOON * s * .62;
    }

    c = 1. - exp(-c * 1.55);
    c = pow(c, vec3(1. / 2.2));
    // A grain of noise hides the steps between near-black shades.
    float grit = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(.06711056, .00583715))));
    gl_FragColor = vec4(c + (grit - .5) / 200., 1.);
}

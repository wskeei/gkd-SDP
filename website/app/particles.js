import { sweep } from "./mark";

// Points keep their identity from the first grain to the last mark. Generate
// all six poses once, then interpolate the same buffers in either backend.
const STRIDE = 7; // x, y, z, size, opacity, palette, falling grain
const TAU = 2 * Math.PI;
const clamp = (n) => Math.max(0, Math.min(1, n));
function generator(seed) {
  return () =>
    (seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0) / 4294967296;
}
function shapePath(d) {
  const path = document.createElementNS("http://www.w3.org/2000/svg", "path");
  path.setAttribute("d", d);
  const length = path.getTotalLength();
  return (t) => path.getPointAtLength(t * length);
}
function clouds(count) {
  const rng = generator(107);
  const paths = [
    shapePath(
      "M-68 -175H68Q100 -175 100 -143V143Q100 175 68 175H-68Q-100 175 -100 143V-143Q-100 -175 -68 -175Z",
    ),
    shapePath(
      "M0 -172C43 -145 90 -134 139 -128V-20C137 62 79 120 0 169C-79 120 -137 62 -139 -20V-128Q-64 -141 0 -172Z",
    ),
    shapePath(
      "M-175 65Q-159 65 -146 48T-119 35T-90 51T-67 43L-40 0L-12 18L14 -95L42 -51L70 -65L94 9L122 -23L147 -5L173 -41",
    ),
  ];
  const logoCtx = document.createElement("canvas").getContext("2d");
  if (!logoCtx || typeof Path2D === "undefined") return null;
  const mark = new Path2D(sweep);
  const sets = Array.from(
    { length: 6 },
    () => new Float32Array(count * STRIDE),
  );
  const jitter = (n = 2) => (rng() - 0.5) * n;
  for (let i = 0; i < count; i++) {
    const t = rng(),
      u = rng(),
      v = rng(),
      a = TAU * u;
    const white = 0.64 + rng() * 0.3;
    const set = (
      scene,
      x,
      y,
      z = 0,
      size = 2.2,
      alpha = white,
      hue = 0,
      fall = 0,
    ) => sets[scene].set([x, y, z, size, alpha, hue, fall], i * STRIDE);
    // A surface of revolution: highlighted glass rims and granular sand piles.
    if (t < 0.45) {
      const y = (v < 0.5 ? -1 : 1) * 195 * Math.pow(rng(), 0.53),
        r = 7 + (151 * (1 - Math.cos((Math.PI * Math.abs(y)) / 195))) / 2;
      set(0, r * Math.cos(a), y, r * Math.sin(a), 2.25, 0.33 + u * 0.35);
    } else if (t < 0.59) {
      const r = 158 + jitter(7);
      set(0, r * Math.cos(a), v < 0.5 ? -196 : 196, r * Math.sin(a), 2.8, 0.82);
    } else if (t < 0.95) {
      const upper = v < 0.53,
        r = (upper ? 101 : 113) * Math.sqrt(rng()),
        y = upper ? -124 + (0.5 - rng()) * 4 : 149 + r * 0.38;
      if (upper && u < 0.45) {
        const h = 124 * Math.sqrt(rng()),
          radius = 5 + (151 * (1 - Math.cos((Math.PI * h) / 195))) / 2;
        set(0, radius * Math.cos(a), -h, radius * Math.sin(a), 3.0, 0.92, 1);
      } else set(0, r * Math.cos(a), y, r * Math.sin(a), 3.1, 0.92, 1);
    } else set(0, jitter(9), rng() * 149, jitter(4), 2.7, 0.94, 1, 1);
    const stroke = (scene, path, hue, width = 5) => {
      const p = path(u);
      set(
        scene,
        p.x + jitter(width),
        p.y + jitter(width),
        0,
        2.2 + rng() * 0.8,
        white,
        hue,
      );
    };
    if (t < 0.78)
      stroke(1, paths[0], 0); // phone frame, quiet screen, and progress line
    else if (t < 0.85) set(1, jitter(58), -149 + jitter(4), 0, 2.6, white, 0);
    else if (t < 0.94) set(1, jitter(67), 151 + jitter(4), 0, 2.8, 0.95, 1);
    else {
      const r = 30 + jitter(5);
      set(1, Math.cos(a) * r, Math.sin(a) * r, 0, 2.8, 0.97, 1);
    }
    if (t < 0.42) {
      const r = 145 + jitter(3);
      set(2, r * Math.cos(a), r * Math.sin(a), 0, 2.4, 0.55);
    } else if (t < 0.8) {
      const angle = -Math.PI / 2 + u * TAU * 0.72,
        r = 126 + jitter(12);
      set(2, r * Math.cos(angle), r * Math.sin(angle), 0, 3, 0.97, 1);
    } else {
      const angle = (Math.floor(u * 60) * TAU) / 60,
        r = 155 + v * (Math.floor(u * 60) % 5 === 0 ? 15 : 6);
      set(2, r * Math.cos(angle), r * Math.sin(angle), 0, 2.1, 0.77);
    }
    if (t < 0.72) stroke(3, paths[1], 0, 6);
    else {
      const r = 52 + jitter(8);
      if (t < 0.91)
        set(3, r * Math.cos(a), r * Math.sin(a) - 9, 0, 2.9, 0.99, 1);
      else set(3, jitter(55), -9 + jitter(6), 0, 2.8, 0.99, 1);
    }
    if (t < 0.39) stroke(4, paths[2], 1, 5);
    else if (t < 0.91) {
      const j = Math.floor(u * 17),
        h = [
          29, 45, 69, 54, 44, 82, 99, 78, 164, 135, 124, 105, 75, 91, 77, 88,
          119,
        ][j];
      set(4, -167 + j * 21 + jitter(9), 106 - v * h, 0, 2.4, 0.47, 0);
    } else set(4, jitter(353), 108 + jitter(2), 0, 2, 0.56);
    let x, y;
    do {
      x = rng() * 45 + 7;
      y = rng() * 32 + 7;
    } while (!logoCtx.isPointInPath(mark, x, y));
    const upper = i % 2 === 0;
    set(
      5,
      (upper ? x - 32 : 32 - x) * 6.7,
      (upper ? y - 32 : 32 - y) * 6.7,
      0,
      3.05,
      0.95,
      upper ? 2 : 0,
    );
  }
  return sets;
}
const vert = `attribute vec4 p0,p1; attribute vec3 s0,s1;
uniform vec4 motion; uniform vec2 hour; uniform float scale; varying lowp vec4 tint;
vec2 project(vec4 p,vec3 s,float h){float y=mix(p.y,mod(p.y+motion.z,149.),s.z);float x=p.x*motion.x-p.z*motion.y;float z=p.z*motion.x+p.x*motion.y;return mix(p.xy,vec2(x,y+.235*z),h);}
vec3 ink(float h){return h>1.5?vec3(.314,.894,.737): h>.5?vec3(1.,.39,.14):vec3(.97,.96,.93);}
void main(){float f=motion.w; vec2 p=mix(project(p0,s0,hour.x),project(p1,s1,hour.y),f);float arc=4.*f*(1.-f);p+=arc*vec2(sin(p0.y*.025+p1.y*.02)*24.,cos(p1.x*.023-p0.x*.015)*17.);gl_Position=vec4(p.x/256.,-p.y/256.,0.,1.);gl_PointSize=max(1.,mix(p0.w,p1.w,f)*scale);tint=vec4(mix(ink(s0.y),ink(s1.y),f),mix(s0.x,s1.x,f));}`;
const frag = `precision mediump float; varying lowp vec4 tint;void main(){float mask=1.-smoothstep(.23,.5,length(gl_PointCoord-.5));gl_FragColor=vec4(tint.rgb,tint.a*mask);}`;
function gpu(gl, sets) {
  const prog = gl.createProgram(),
    compiled = [];
  for (const [type, src] of [
    [gl.VERTEX_SHADER, vert],
    [gl.FRAGMENT_SHADER, frag],
  ]) {
    const sh = gl.createShader(type);
    gl.shaderSource(sh, src);
    gl.compileShader(sh);
    gl.attachShader(prog, sh);
    compiled.push(sh);
  }
  gl.linkProgram(prog);
  compiled.forEach((sh) => gl.deleteShader(sh));
  if (!gl.getProgramParameter(prog, gl.LINK_STATUS)) {
    gl.deleteProgram(prog);
    return null;
  }
  gl.useProgram(prog);
  const buffers = sets.map((points) => {
    const b = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, b);
    gl.bufferData(gl.ARRAY_BUFFER, points, gl.STATIC_DRAW);
    return b;
  });
  const pos = ["p0", "p1"].map((n) => gl.getAttribLocation(prog, n)),
    sty = ["s0", "s1"].map((n) => gl.getAttribLocation(prog, n));
  const loc = (n) => gl.getUniformLocation(prog, n),
    motion = loc("motion"),
    hour = loc("hour"),
    scale = loc("scale");
  let bound = -1;
  gl.enable(gl.BLEND);
  gl.blendFuncSeparate(gl.SRC_ALPHA, gl.ONE, gl.ONE, gl.ONE_MINUS_SRC_ALPHA);
  return {
    paint(width, a, b, f, cs, sn, fall) {
      gl.viewport(0, 0, width, width);
      gl.clear(gl.COLOR_BUFFER_BIT);
      if (bound !== a * 10 + b) {
        [a, b].forEach((idx, j) => {
          gl.bindBuffer(gl.ARRAY_BUFFER, buffers[idx]);
          for (const [at, n, off] of [
            [pos[j], 4, 0],
            [sty[j], 3, 16],
          ]) {
            gl.enableVertexAttribArray(at);
            gl.vertexAttribPointer(at, n, gl.FLOAT, false, 28, off);
          }
        });
        bound = a * 10 + b;
      }
      gl.uniform4f(motion, cs, sn, fall, f);
      gl.uniform2f(hour, +(a === 0), +(b === 0));
      gl.uniform1f(scale, width / 512);
      gl.drawArrays(gl.POINTS, 0, sets[0].length / STRIDE);
    },
    dispose() {
      buffers.forEach((b) => gl.deleteBuffer(b));
      gl.deleteProgram(prog);
    },
  };
}
function cpu(ctx, sets) {
  return {
    paint(width, a, b, f, cs, sn, fall) {
      const A = sets[a],
        B = sets[b],
        g = 1 - f,
        arc = 4 * f * g;
      ctx.setTransform(width / 512, 0, 0, width / 512, width / 2, width / 2);
      ctx.clearRect(-256, -256, 512, 512);
      for (let i = 0; i < A.length; i += STRIDE) {
        let ax = A[i],
          ay = A[i + 1],
          bx = B[i],
          by = B[i + 1];
        if (a === 0) {
          const depth = A[i + 2] * cs + ax * sn;
          ax = ax * cs - A[i + 2] * sn;
          ay = (A[i + 6] ? (ay + fall) % 149 : ay) + depth * 0.235;
        }
        // The second endpoint is never the hourglass except when both are zero.
        if (b === 0) {
          bx = ax;
          by = ay;
        }
        const ink = (f < 0.5 ? A : B)[i + 5],
          size = A[i + 3] * g + B[i + 3] * f;
        ctx.fillStyle =
          ink === 2 ? "#50e4bc" : ink === 1 ? "#ff632d" : "#f7f5ee";
        ctx.globalAlpha = A[i + 4] * g + B[i + 4] * f;
        ctx.fillRect(
          ax * g +
            bx * f +
            (arc ? arc * Math.sin(A[i + 1] * 0.025 + B[i + 1] * 0.02) * 24 : 0),
          ay * g +
            by * f +
            (arc ? arc * Math.cos(B[i] * 0.023 - A[i] * 0.015) * 17 : 0),
          size,
          size,
        );
      }
    },
    dispose() {},
  };
}
export function createRenderer(canvas, small) {
  const gl = canvas.getContext("webgl", {
    antialias: false,
    alpha: true,
    powerPreference: "low-power",
  });
  const sets = clouds(gl ? (small ? 1850 : 4200) : small ? 560 : 950);
  if (!sets) return null;
  const ctx = gl ? null : canvas.getContext("2d");
  const engine = gl ? gpu(gl, sets) : ctx ? cpu(ctx, sets) : null;
  if (!engine) return null;
  return {
    resize(cssWidth) {
      const w = Math.max(
        1,
        Math.round(
          cssWidth * Math.min(window.devicePixelRatio || 1, small ? 1.5 : 2),
        ),
      );
      if (canvas.width !== w || canvas.height !== w) {
        canvas.width = w;
        canvas.height = w;
      }
    },
    draw(position, time) {
      const a = Math.floor(position),
        b = Math.min(5, a + 1),
        t = clamp(position - a),
        f = t * t * (3 - 2 * t);
      engine.paint(
        canvas.width,
        a,
        b,
        f,
        Math.cos(time * 0.1),
        Math.sin(time * 0.1),
        (time * 82) % 149,
      );
    },
    dispose: engine.dispose,
  };
}

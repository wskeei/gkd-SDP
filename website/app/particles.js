// Positions use a 600 × 600 design grid, projected from circular cross-sections.
function geometry() {
  const points = [];
  let seed = 42;
  function random() {
    seed = (1664525 * seed + 1013904223) >>> 0;
    return seed / 4294967296;
  }
  function ring(radius, y, count, alpha, orange, size, jitter = 0) {
    for (let j = 0; j < count; j++) {
      const angle =
        ((j + (count === 1 ? random() : y * 0.035)) * Math.PI * 2) / count;
      const r = radius + random() * jitter;
      points.push([
        r * Math.cos(angle),
        y + random() * jitter,
        r * Math.sin(angle),
        alpha * (0.45 + 0.55 * random()),
        orange,
        size,
      ]);
    }
  }
  for (const sign of [-1, 1]) {
    for (let y = 0; y < 200; y += 3.4) {
      const r = 8 + (160 * (1 - Math.cos((y * Math.PI) / 200))) / 2;
      ring(r, sign * y, Math.ceil(r * 1.36), 0.86, 0, 1.95);
    }
    for (let i = 0; i < 4; i++) ring(168 - i * 2, sign * 200, 330, 0.96, 0, 2);
    ring(200, sign * 200, 130, 0.56, 0, 1.45);
  }
  for (let y = 5; y < 124; y += 2.5) {
    const r = 4 + (158 * (1 - Math.cos((y * Math.PI) / 200))) / 2;
    ring(r, -y, Math.ceil(r * 1.75), 0.98, 1, 2.35, 3);
  }
  for (let r = 1; r < 113; r += 2.8) {
    ring(r, -123, Math.ceil(r * 1.6), 0.95, 1, 2.25, 4);
    ring(r, 146 + r * 0.44, Math.ceil(r * 1.6), 1, 1, 2.4, 4);
  }
  for (let i = 0; i < 420; i++) {
    points.push([
      (random() - 0.5) * 12,
      random() * 148,
      random() * 10,
      random(),
      1,
      2,
      true,
    ]);
  }
  for (let i = 0; i < 900; i++) {
    ring(
      180 + random() * 100,
      random() * 470 - 235,
      1,
      random() * 0.65,
      i % 2,
      1.6,
      6,
    );
  }
  return points;
}

function gpu(gl, points) {
  const data = new Float32Array(
    points.flatMap(([x, y, z, alpha, orange, size, falling]) => [
      x,
      y,
      z,
      alpha,
      orange,
      size,
      falling ? 1 : 0,
    ]),
  );
  const program = gl.createProgram();
  function shader(type, source) {
    const sh = gl.createShader(type);
    gl.shaderSource(sh, source);
    gl.compileShader(sh);
    gl.attachShader(program, sh);
    gl.deleteShader(sh);
  }
  shader(
    gl.VERTEX_SHADER,
    `
    attribute vec4 point;
    attribute vec3 style;
    uniform vec4 motion;
    uniform float scale;
    varying lowp vec4 color;
    void main() {
      float y = style.z > .5 ? mod(point.y + motion.w, 148.) : point.y;
      float x = point.x * motion.x - point.z * motion.y + y * motion.z;
      float depth = point.z * motion.x + point.x * motion.y;
      gl_Position = vec4(x / 300., -(y + depth * .235) / 300., 0., 1.);
      gl_PointSize = style.y * scale;
      color = vec4(mix(vec3(.97,.93,.87), vec3(1.,.32,.075), style.x), point.w * (.77 + depth * .002));
    }`,
  );
  shader(
    gl.FRAGMENT_SHADER,
    `
    varying lowp vec4 color;
    void main() {
      gl_FragColor = color * (1. - smoothstep(.28,.5,length(gl_PointCoord - .5)));
    }`,
  );
  gl.linkProgram(program);
  if (!gl.getProgramParameter(program, gl.LINK_STATUS))
    throw Error(gl.getProgramInfoLog(program));
  gl.useProgram(program);
  const buffer = gl.createBuffer();
  gl.bindBuffer(gl.ARRAY_BUFFER, buffer);
  gl.bufferData(gl.ARRAY_BUFFER, data, gl.STATIC_DRAW);
  for (const [name, size, offset] of [
    ["point", 4, 0],
    ["style", 3, 16],
  ]) {
    const location = gl.getAttribLocation(program, name);
    gl.enableVertexAttribArray(location);
    gl.vertexAttribPointer(location, size, gl.FLOAT, false, 28, offset);
  }
  const motion = gl.getUniformLocation(program, "motion");
  const scale = gl.getUniformLocation(program, "scale");
  gl.enable(gl.BLEND);
  gl.blendFuncSeparate(gl.SRC_ALPHA, gl.ONE, gl.ONE, gl.ONE_MINUS_SRC_ALPHA);
  return {
    paint(width, cos, sin, tilt, drop) {
      gl.viewport(0, 0, width, width);
      gl.clear(gl.COLOR_BUFFER_BIT);
      gl.uniform1f(scale, width / 600);
      gl.uniform4f(motion, cos, sin, tilt, drop);
      gl.drawArrays(gl.POINTS, 0, points.length);
    },
    dispose() {
      gl.deleteBuffer(buffer);
      gl.deleteProgram(program);
    },
  };
}

function fallback(ctx, points) {
  return {
    paint(width, cos, sin, tilt, drop) {
      const scale = width / 600;
      ctx.setTransform(scale, 0, 0, scale, width / 2, width / 2);
      ctx.clearRect(-300, -300, 600, 600);
      for (const [x, y, z, alpha, orange, size, falling] of points) {
        const depth = z * cos + x * sin;
        const height = falling ? (y + drop) % 148 : y;
        ctx.globalAlpha = alpha * (0.77 + depth * 0.002);
        ctx.fillStyle = orange ? "#ff632d" : "#fff4df";
        ctx.fillRect(
          x * cos - z * sin + height * tilt,
          height + depth * 0.235,
          size,
          size,
        );
      }
    },
    dispose() {},
  };
}

export function createRenderer(canvas) {
  const points = geometry();
  const gl = canvas.getContext("webgl", { antialias: false });
  const renderer = gl
    ? gpu(gl, points)
    : fallback(canvas.getContext("2d"), points);
  return {
    dispose: renderer.dispose,
    draw(time, tilt) {
      const width = Math.round(
        canvas.clientWidth * Math.min(devicePixelRatio, 2),
      );
      if (canvas.width !== width) canvas.width = canvas.height = width;
      const angle = time * 0.105 + tilt;
      renderer.paint(
        width,
        Math.cos(angle),
        Math.sin(angle),
        tilt,
        (time * 96) % 148,
      );
    },
  };
}

#version 110
uniform vec2 u_resolution;
uniform vec2 u_camPos;
uniform float u_zoom;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1,311.7))) * 45552.1123);
}

float noise(vec2 p) {
    vec2 i=floor(p);
    vec2 f=fract(p);
    vec2 u=f*f*(3.0-2.0*f);
    return mix(
    mix(hash(i),hash(i+vec2(1.0,0.0)),u.x),
    mix(hash(i+vec2(0.0,1.0)),hash(i+vec2(1.0,1.0)),u.x),
    u.y);
}

float fbm(vec2 p) {
    float value=0.0;
    float amp=0.5;
    for(int i=0;i<6;i++) {
        value+=noise(p)*amp;
        p*=2.0;
        amp*=0.5;
    }
    return value;
}

float ridge(vec2 p) {
    float value=0.0;
    float amp=0.5;
    for(int i=0;i<5;i++) {
        float n=noise(p);
        n=1.0-abs(n*2.0-1.0);
        value+=n*amp;
        p*=2.0;
        amp*=0.5;
    }
    return value;
}

float continentShape(vec2 p) {
    float c = fbm(p * 0.0095);
    return smoothstep(0.04, 0.32, c);
}

float terrain(vec2 p) {
    p *= 0.1;

    float continent = continentShape(p);

    float mountains = ridge(p * 0.015);
    float hills = fbm(p * 0.05);

    float landDetail = mountains * 0.35 + hills * 0.08;
    float h = continent * (0.52 + landDetail);

    return clamp(h, 0.0, 1.0);
}

float continentRaw(vec2 p) { return fbm(p*0.3*0.002); }

vec3 desaturate(vec3 color, float amount) {
    float gray = dot(color, vec3(0.299, 0.587, 0.114));
    return mix(color, vec3(gray), amount);
}

float cityMask(vec2 p) {
    float c = continentRaw(p);
    float mask = smoothstep(0.1, 0.8, c);
    float variation = fbm(p * 0.01);
    mask *= smoothstep(0.25, 0.45, variation);
    return mask;
}

vec3 cityPattern(vec2 p, float h) {
    vec2 blockSize = vec2(40.0);
    vec2 blockF = fract(p / blockSize);
    float mainRoadWidth = 0.04;
    float mainRoad = step(mainRoadWidth, blockF.x) * step(mainRoadWidth, blockF.y) * step(blockF.x, 1.0 - mainRoadWidth) * step(blockF.y, 1.0 - mainRoadWidth);
    vec2 buildingSize = vec2(6.0);
    vec2 bCell = floor(p / buildingSize);
    vec2 bF = fract(p / buildingSize);
    float buildingId = hash(bCell);
    float sizeVar = 0.10 + 0.15 * hash(bCell + 3.7);
    float building = step(sizeVar, bF.x) * step(sizeVar, bF.y) * step(bF.x, 1.0 - sizeVar) * step(bF.y, 1.0 - sizeVar);
    vec3 buildingColor = mix(vec3(0.50,0.49,0.47), vec3(0.68,0.66,0.62), buildingId);
    vec3 streetColor = vec3(0.33,0.32,0.31);
    vec3 mainRoadColor = vec3(0.28,0.27,0.26);
    vec3 result = mix(streetColor, buildingColor, building);
    result = mix(mainRoadColor, result, mainRoad);
    return result;
}

void main() {
    vec2 uv = (gl_FragCoord.xy - u_resolution*0.5) / u_resolution.y;
    vec2 world = u_camPos + uv * u_zoom;

    float h = terrain(world);

    float e = 1.0;
    float hx = terrain(world + vec2(e, 0.0));
    float hy = terrain(world + vec2(0.0, e));
    vec3 normal = normalize(vec3(h - hx, h - hy, 0.08));
    vec3 light = normalize(vec3(-0.5, -0.4, 0.8));
    float diffuse = max(dot(normal, light), 0.0);
    float lighting = 0.55 + diffuse * 0.55;

    float boundaryWarp = (fbm(world * 0.02) - 0.5) * 0.05;
    float hb = h + boundaryWarp;

    vec3 deepWater    = vec3(0.03, 0.09, 0.20);
    vec3 shallowWater = vec3(0.14, 0.28, 0.36);
    vec3 gravel       = vec3(0.48, 0.46, 0.42);
    vec3 tundraLow    = vec3(0.34, 0.36, 0.28);
    vec3 tundraHigh   = vec3(0.42, 0.40, 0.32);
    vec3 rock         = vec3(0.40, 0.39, 0.38);
    vec3 snow         = vec3(0.88, 0.89, 0.90);

    vec3 color;
    if (hb < 0.14) {
        color = mix(deepWater, shallowWater, smoothstep(0.04, 0.14, hb));
    } else if (hb < 0.20) {
        color = mix(shallowWater, gravel, smoothstep(0.14, 0.20, hb));
    } else if (hb < 0.28) {
        color = mix(gravel, tundraLow, smoothstep(0.20, 0.28, hb));
    } else if (hb < 0.50) {
        color = mix(tundraLow, tundraHigh, smoothstep(0.28, 0.50, hb));
    } else if (hb < 0.68) {
        color = mix(tundraHigh, rock, smoothstep(0.50, 0.68, hb));
    } else {
        color = mix(rock, snow, smoothstep(0.68, 0.92, hb));
    }

    color *= lighting;
    color = desaturate(color, 0.80);

    float detailLarge = fbm(world * 0.6);
    float detailFine  = noise(world * 3.0);
    float detail = detailLarge * 0.6 + detailFine * 0.4;
    color *= 0.90 + detail * 0.18;

    gl_FragColor = vec4(color, 1.0);
}

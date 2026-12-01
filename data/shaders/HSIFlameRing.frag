#version 110

varying vec2 v_texCoord;

uniform float u_time;
uniform float level;

//----------------------------------------------------
// Random / Noise
//----------------------------------------------------

float hash(vec2 p)
{
    return fract(sin(dot(p, vec2(127.1,311.7))) * 43758.5453123);
}

float noise(vec2 p)
{
    vec2 i = floor(p);
    vec2 f = fract(p);

    float a = hash(i);
    float b = hash(i + vec2(1.0,0.0));
    float c = hash(i + vec2(0.0,1.0));
    float d = hash(i + vec2(1.0,1.0));

    vec2 u = f*f*(3.0-2.0*f);

    return mix(
    mix(a,b,u.x),
    mix(c,d,u.x),
    u.y
    );
}

float fbm(vec2 p)
{
    float v = 0.0;
    float a = 0.5;

    mat2 m = mat2(
    1.6,1.2,
    -1.2,1.6
    );

    for(int i=0;i<5;i++)
    {
        v += noise(p)*a;
        p = m*p;
        a *= 0.5;
    }

    return v;
}

//----------------------------------------------------

void main()
{
    vec2 uv = v_texCoord - 0.5;

    float dist = length(uv);

    float angle = atan(uv.y,uv.x);

    //------------------------------------------------
    // Ring parameters
    //------------------------------------------------

    float innerRadius = 0.16;
    float baseOuterRadius = 0.42;

    //------------------------------------------------
    // Large-scale distortion
    //------------------------------------------------

    float largeNoise =
    fbm(vec2(angle*2.0,u_time*0.15));

    float outerRadius =
    baseOuterRadius
    + (largeNoise-0.5)*0.08;

    //------------------------------------------------
    // Radial coordinate
    //------------------------------------------------

    float radial =
    (dist-innerRadius)/
    (outerRadius-innerRadius);

    radial = clamp(radial,0.0,1.5);

    //------------------------------------------------
    // Flow field
    //------------------------------------------------

    vec2 flow =
    vec2(
    fbm(vec2(angle*4.0,u_time*0.5)),
    fbm(vec2(angle*4.0+7.3,u_time*0.5))
    )-0.5;

    //------------------------------------------------
    // Flame UV
    //------------------------------------------------

    vec2 flameUV =
    vec2(
    angle*4.0,
    radial*5.0-u_time*1.8
    );

    flameUV += flow*0.6;

    //------------------------------------------------
    // Multi-octave flames
    //------------------------------------------------

    float flame1 =
    fbm(flameUV);

    float flame2 =
    fbm(flameUV*2.0+13.5);

    float flame3 =
    fbm(flameUV*4.0+41.2);

    float flames =
    flame1*0.60
    + flame2*0.28
    + flame3*0.12;

    flames = pow(flames,1.8);

    //------------------------------------------------
    // Flame tongues
    //------------------------------------------------

    float tongues =
    sin(
    angle*18.0
    + flames*5.0
    - u_time*4.0
    );

    tongues =
    tongues*0.5+0.5;

    flames *=
    mix(
    0.75,
    1.25,
    tongues
    );

    //------------------------------------------------
    // Outer flame expansion
    //------------------------------------------------

    float dynamicOuter =
    outerRadius
    + flames*0.10;

    //------------------------------------------------
    // Ring mask
    //------------------------------------------------

    float innerMask =
    smoothstep(
    innerRadius,
    innerRadius+0.03,
    dist
    );

    float outerMask =
    1.0-
    smoothstep(
    dynamicOuter-0.08,
    dynamicOuter,
    dist
    );

    float ringMask =
    innerMask*outerMask;

    //------------------------------------------------
    // Halo
    //------------------------------------------------

    float halo =
    1.0-
    smoothstep(
    dynamicOuter,
    dynamicOuter+0.12,
    dist
    );

    halo *= flames;

    //------------------------------------------------
    // Edge fade
    //------------------------------------------------

    float edge =
    1.0-radial;

    edge = clamp(edge,0.0,1.0);

    float intensity =
    flames*edge
    + halo*0.5;

    intensity =
    clamp(intensity,0.0,1.0);

    //------------------------------------------------
    // Colors
    //------------------------------------------------

    vec3 c0 = vec3(0.18,0.00,0.00);
    vec3 c1 = vec3(0.75,0.08,0.00);
    vec3 c2 = vec3(1.00,0.42,0.02);
    vec3 c3 = vec3(1.00,0.82,0.25);
    vec3 c4 = vec3(1.00,1.00,0.90);

    vec3 color =
    mix(c0,c1,
    smoothstep(
    0.05,
    0.25,
    intensity));

    color =
    mix(color,c2,
    smoothstep(
    0.25,
    0.45,
    intensity));

    color =
    mix(color,c3,
    smoothstep(
    0.45,
    0.70,
    intensity));

    color =
    mix(color,c4,
    smoothstep(
    0.70,
    1.00,
    intensity));

    //------------------------------------------------
    // Alpha
    //------------------------------------------------

    float alpha =
    max(
    ringMask,
    halo*0.35
    );

    alpha *= intensity;

    alpha *= level;

    alpha =
    clamp(alpha,0.0,1.0);

    //------------------------------------------------

    gl_FragColor =
    vec4(color*alpha,alpha);
}
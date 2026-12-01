#version 110

varying vec2 v_texCoord;

uniform vec2 u_resolution;
uniform vec2 u_camPos;
uniform float u_zoom;

float hash(vec2 p)
{
    return fract(sin(dot(p, vec2(127.1,311.7))) * 43758.5453123);
}

float noise(vec2 p)
{
    vec2 i=floor(p);
    vec2 f=fract(p);

    vec2 u=f*f*(3.0-2.0*f);

    return mix(
    mix(hash(i),hash(i+vec2(1.0,0.0)),u.x),
    mix(hash(i+vec2(0.0,1.0)),hash(i+vec2(1.0,1.0)),u.x),
    u.y);
}

float fbm(vec2 p)
{
    float value=0.0;
    float amp=0.5;

    for(int i=0;i<6;i++)
    {
        value+=noise(p)*amp;
        p*=2.0;
        amp*=0.5;
    }

    return value;
}

float ridge(vec2 p)
{
    float value=0.0;
    float amp=0.5;

    for(int i=0;i<5;i++)
    {
        float n=noise(p);

        n=1.0-abs(n*2.0-1.0);

        value+=n*amp;

        p*=2.0;
        amp*=0.5;
    }

    return value;
}

float terrain(vec2 p)
{
    float continent=fbm(p*0.002);

    continent=smoothstep(0.35,0.75,continent);

    float mountains=ridge(p*0.015);

    float hills=fbm(p*0.05);

    float h=
    continent*0.55+
    mountains*0.30+
    hills*0.15;

    return clamp(h,0.0,1.0);
}

void main()
{

    vec2 uv=(gl_FragCoord.xy-u_resolution*0.5)/u_resolution.y;

    vec2 world=u_camPos+uv*u_zoom;


    float h=terrain(world);

    float e=1.0;

    float hx=terrain(world+vec2(e,0.0));
    float hy=terrain(world+vec2(0.0,e));

    vec3 normal=normalize(vec3(
    h-hx,
    h-hy,
    0.08
    ));


    vec3 light=normalize(vec3(-0.5,-0.4,0.8));

    float diffuse=max(dot(normal,light),0.0);

    float lighting=0.45+diffuse*0.75;


    vec3 deepWater=vec3(0.02,0.08,0.28);
    vec3 shallowWater=vec3(0.10,0.35,0.70);

    vec3 sand=vec3(0.86,0.80,0.55);

    vec3 grass1=vec3(0.18,0.48,0.18);
    vec3 grass2=vec3(0.30,0.60,0.22);

    vec3 rock=vec3(0.45,0.43,0.40);

    vec3 snow=vec3(0.95);

    vec3 color;

    if(h<0.36)
    {
        color=mix(
        deepWater,
        shallowWater,
        smoothstep(0.15,0.36,h)
        );
    }
    else if(h<0.42)
    {
        color=mix(
        shallowWater,
        sand,
        smoothstep(0.36,0.42,h)
        );
    }
    else if(h<0.60)
    {
        color=mix(
        grass1,
        grass2,
        smoothstep(0.42,0.60,h)
        );
    }
    else if(h<0.82)
    {
        color=mix(
        grass2,
        rock,
        smoothstep(0.60,0.82,h)
        );
    }
    else
    {
        color=mix(
        rock,
        snow,
        smoothstep(0.82,1.0,h)
        );
    }
    color*=lighting;

    float detail=noise(world*1.5);

    color*=0.96+detail*0.08;

    gl_FragColor=vec4(color,1.0);
}
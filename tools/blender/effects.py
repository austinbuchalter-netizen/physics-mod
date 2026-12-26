"""Builds and renders the black hole and explosion animations of Laws of Reality with Blender's Cycles renderer.

Render an animation into the mod's textures:
    blender --background --python tools/blender/effects.py -- black_hole
    blender --background --python tools/blender/effects.py -- explosion

Open a scene in Blender instead, to look at it or change it:
    blender --python tools/blender/effects.py -- black_hole --open

Useful options: --samples 32 (faster, noisier), --frames 0 8 16 (only these frames, no sheet), --size 512, --out FOLDER
"""

import argparse
import math
import os
import sys
import tempfile
import time

import bpy
import numpy as np

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
TEXTURES = os.path.join(ROOT, "src", "main", "resources", "assets", "laws-of-reality", "textures", "entity")

# Layout of the sheets. BlackHoleRenderer.java has the same numbers.
SHEETS = {
    "black_hole": {"columns": 8, "rows": 4, "samples": 24},
    "explosion": {"columns": 8, "rows": 6, "samples": 48},
}

# ---------------------------------------------------------------- black hole settings, in Schwarzschild radii
DISC_INNER = 2.6
DISC_OUTER = 8.2
CAMERA_DISTANCE = 30.0
CAMERA_ELEVATION = 11.0  # degrees above the disc
VIEW_HALF_WIDTH = 9.4  # the shadow of the hole is 2.6 wide, so it covers 27.7% of the picture
DISC_TEMPERATURE = 5000.0  # kelvin at the inner edge; lower is redder, higher is bluer
DISC_BRIGHTNESS = 2.3
DISC_TURNS = 0.9  # turns of the inner edge per loop
LENS_SHELLS = 96

# ---------------------------------------------------------------- explosion settings
FIRST_TEMPERATURE = 9000.0  # kelvin of the hottest fire at the start and at the end
LAST_TEMPERATURE = 2700.0
FIRE_BRIGHTNESS = 9.0
SMOKE_DENSITY = 22.0
SMOKE_COLOR = (0.055, 0.042, 0.045)
SPIKES = 1.1  # how much the fireball reaches out in some directions


class Nodes:
    """Short names for building shader math."""

    def __init__(self, tree):
        self.tree = tree

    def add(self, kind, **settings):
        node = self.tree.nodes.new(kind)
        for name, value in settings.items():
            setattr(node, name, value)
        return node

    def link(self, value, socket):
        if isinstance(value, (int, float)):
            socket.default_value = value
        elif isinstance(value, (tuple, list)):
            for i, part in enumerate(value):
                socket.default_value[i] = part
        else:
            self.tree.links.new(value, socket)

    def math(self, operation, *values, clamp=False):
        node = self.add("ShaderNodeMath", operation=operation, use_clamp=clamp)
        for socket, value in zip(node.inputs, values):
            self.link(value, socket)
        return node.outputs[0]

    def vector(self, operation, *values, output="Vector"):
        node = self.add("ShaderNodeVectorMath", operation=operation)
        # Blender only offers the inputs that the operation uses.
        used = [socket for socket in node.inputs if socket.enabled]
        for socket, value in zip(used, values):
            self.link(value, socket)
        return node.outputs[output]

    def combine(self, x, y, z):
        node = self.add("ShaderNodeCombineXYZ")
        for socket, value in zip(node.inputs, (x, y, z)):
            self.link(value, socket)
        return node.outputs[0]

    def noise(self, vector, scale, detail, w=None, roughness=0.55):
        node = self.add("ShaderNodeTexNoise", noise_dimensions="3D" if w is None else "4D")
        self.link(vector, node.inputs["Vector"])
        node.inputs["Scale"].default_value = scale
        node.inputs["Detail"].default_value = detail
        node.inputs["Roughness"].default_value = roughness
        if w is not None:
            self.link(w, node.inputs["W"])
        return node.outputs[0]

    def progress(self, frames):
        """0 at the first frame, just below 1 at the last one."""
        node = self.add("ShaderNodeValue", label="Animation progress")
        node.outputs[0].driver_add("default_value").driver.expression = "frame / %d" % frames
        return node.outputs[0]


def new_material(name):
    material = bpy.data.materials.new(name)
    if material.node_tree is None:
        material.use_nodes = True
    material.node_tree.nodes.clear()
    return material, Nodes(material.node_tree)


def new_object(name, data, material=None):
    item = bpy.data.objects.new(name, data)
    bpy.context.scene.collection.objects.link(item)
    if material is not None:
        data.materials.append(material)
    return item


def sphere_mesh(name, segments=512, rings=256):
    vertices = [(0, 0, 1)]
    for ring in range(1, rings):
        polar = math.pi * ring / rings
        for segment in range(segments):
            around = 2 * math.pi * segment / segments
            vertices.append((math.sin(polar) * math.cos(around), math.sin(polar) * math.sin(around), math.cos(polar)))
    vertices.append((0, 0, -1))
    faces = [(0, 1 + s, 1 + (s + 1) % segments) for s in range(segments)]
    for ring in range(rings - 2):
        a = 1 + ring * segments
        b = a + segments
        faces += [(a + s, b + s, b + (s + 1) % segments, a + (s + 1) % segments) for s in range(segments)]
    last = 1 + (rings - 2) * segments
    faces += [(len(vertices) - 1, last + (s + 1) % segments, last + s) for s in range(segments)]
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata(vertices, [], faces)
    mesh.polygons.foreach_set("use_smooth", [True] * len(mesh.polygons))
    mesh.update()
    return mesh


def add_camera(distance, elevation, half_width):
    camera = bpy.data.cameras.new("Camera")
    camera.sensor_width = 36
    camera.lens = 18 * distance / half_width
    camera.clip_end = 1000
    item = new_object("Camera", camera)
    angle = math.radians(elevation)
    item.location = (0, -distance * math.cos(angle), distance * math.sin(angle))
    item.rotation_euler = (math.pi / 2 - angle, 0, 0)
    bpy.context.scene.camera = item


# ---------------------------------------------------------------- black hole

def flat_radius(radius):
    """Radius in the coordinates where gravity acts like glass, for a radius measured around the black hole."""
    return (radius - 0.5 + math.sqrt(radius * radius - radius)) / 2


def refraction(radius):
    """Light near a black hole bends exactly as in glass with this refractive index (isotropic Schwarzschild metric)."""
    return (1 + 0.25 / radius) ** 3 / (1 - 0.25 / radius)


def build_black_hole(frames):
    """Gravity is made of nested glass shells, so Cycles bends the light and nothing has to be faked or composited."""
    ball = sphere_mesh("Ball")

    # Light that gets this close never comes back.
    material, nodes = new_material("Event horizon")
    output = nodes.add("ShaderNodeOutputMaterial")
    black = nodes.add("ShaderNodeEmission")
    black.inputs["Strength"].default_value = 0
    nodes.link(black.outputs[0], output.inputs["Surface"])
    core = new_object("Event horizon", ball.copy(), material)
    core.scale = (0.94,) * 3

    material, nodes = new_material("Bent space")
    output = nodes.add("ShaderNodeOutputMaterial")
    glass = nodes.add("ShaderNodeBsdfRefraction")
    glass.inputs["Color"].default_value = (1, 1, 1, 1)
    glass.inputs["Roughness"].default_value = 0
    info = nodes.add("ShaderNodeObjectInfo")
    split = nodes.add("ShaderNodeSeparateColor")
    nodes.link(info.outputs["Color"], split.inputs[0])
    nodes.link(nodes.math("ADD", split.outputs[0], 1.0), glass.inputs["IOR"])
    nodes.link(glass.outputs[0], output.inputs["Surface"])
    ball.materials.append(material)
    radii = np.geomspace(0.97, 24.0, LENS_SHELLS)
    outside = 1.0
    for i, radius in reversed(list(enumerate(radii))):
        # Each shell has the index halfway to the next one. An object's color carries its value to the shared material.
        inner = radii[i - 1] if i > 0 else radius * 0.985
        inside = refraction(math.sqrt(radius * inner))
        shell = new_object("Bent space %02d" % i, ball)
        shell.scale = (radius,) * 3
        shell.color = (inside / outside - 1.0, 0, 0, 1)
        outside = inside

    build_disc(frames)
    add_camera(CAMERA_DISTANCE, CAMERA_ELEVATION, VIEW_HALF_WIDTH)


def build_disc(frames):
    segments = 512
    edges = [flat_radius(DISC_INNER), flat_radius(DISC_OUTER)]
    vertices = [(r * math.cos(2 * math.pi * s / segments), r * math.sin(2 * math.pi * s / segments), 0) for r in edges for s in range(segments)]
    faces = [(s, segments + s, segments + (s + 1) % segments, (s + 1) % segments) for s in range(segments)]
    mesh = bpy.data.meshes.new("Accretion disc")
    mesh.from_pydata(vertices, [], faces)
    material, n = new_material("Accretion disc")
    new_object("Accretion disc", mesh, material)

    t = n.progress(frames)
    geometry = n.add("ShaderNodeNewGeometry")
    position = n.add("ShaderNodeSeparateXYZ")
    n.link(geometry.outputs["Position"], position.inputs[0])
    x, y = position.outputs[0], position.outputs[1]
    flat = n.math("SQRT", n.math("ADD", n.math("MULTIPLY", x, x), n.math("MULTIPLY", y, y)))
    radius = n.math("MULTIPLY", flat, n.math("POWER", n.math("ADD", n.math("DIVIDE", 0.25, flat), 1.0), 2.0))
    angle = n.math("ARCTAN2", y, x)
    relative = n.math("DIVIDE", DISC_INNER, radius)

    # Kepler: the inside turns faster. The pattern would wind up forever, so two copies fade in and out half a loop apart.
    speed = n.math("MULTIPLY", n.math("POWER", relative, 1.5), DISC_TURNS * 2 * math.pi)
    layers = []
    for shift in (0.0, 0.5):
        phase = n.math("FRACT", n.math("ADD", t, shift))
        weight = n.math("SUBTRACT", 1.0, n.math("ABSOLUTE", n.math("SUBTRACT", n.math("MULTIPLY", phase, 2.0), 1.0)))
        turned = n.math("SUBTRACT", angle, n.math("MULTIPLY", speed, n.math("SUBTRACT", phase, 0.5)))
        around = n.combine(n.math("MULTIPLY", n.math("COSINE", turned), 1.5), n.math("MULTIPLY", n.math("SINE", turned), 1.5),
                           n.math("ADD", n.math("MULTIPLY", radius, 2.4), 40 * shift))
        layers.append(n.math("MULTIPLY", n.noise(around, 1.6, 8, roughness=0.62), weight))
    pattern = n.math("ADD", *layers)
    streaks = n.math("POWER", n.math("MULTIPLY", n.math("SUBTRACT", pattern, 0.33), 3.0, clamp=True), 1.5)

    # Bright at the inner edge, thinning out toward the outer one.
    across = n.math("DIVIDE", n.math("SUBTRACT", radius, DISC_INNER), DISC_OUTER - DISC_INNER, clamp=True)
    falloff = n.math("MULTIPLY", n.math("POWER", n.math("SUBTRACT", 1.0, across), 1.3), n.math("ADD", n.math("MULTIPLY", across, 14.0), 0.15, clamp=True))

    # The side that turns toward the viewer looks brighter and bluer, and gravity makes everything a little redder.
    velocity = n.combine(n.math("DIVIDE", n.math("MULTIPLY", y, -1.0), flat), n.math("DIVIDE", x, flat), 0.0)
    towards = n.vector("DOT_PRODUCT", geometry.outputs["Incoming"], velocity, output="Value")
    orbit = n.math("SQRT", n.math("DIVIDE", 0.5, n.math("SUBTRACT", radius, 1.0)))
    gravity = n.math("SQRT", n.math("SUBTRACT", 1.0, n.math("DIVIDE", 1.5, radius)))
    shift = n.math("DIVIDE", gravity, n.math("SUBTRACT", 1.0, n.math("MULTIPLY", n.math("MULTIPLY", towards, orbit), 0.75)))

    light = n.add("ShaderNodeEmission")
    color = n.add("ShaderNodeBlackbody")
    n.link(n.math("MULTIPLY", n.math("MULTIPLY", n.math("POWER", relative, 0.62), shift), DISC_TEMPERATURE), color.inputs[0])
    n.link(color.outputs[0], light.inputs["Color"])
    glow = n.math("MULTIPLY", falloff, n.math("ADD", n.math("MULTIPLY", streaks, 1.5), 0.2))
    n.link(n.math("MULTIPLY", n.math("MULTIPLY", glow, n.math("POWER", shift, 3.0)), DISC_BRIGHTNESS), light.inputs["Strength"])
    opacity = n.math("MULTIPLY", falloff, n.math("ADD", n.math("MULTIPLY", streaks, 2.2), 0.7), clamp=True)
    mix = n.add("ShaderNodeMixShader")
    n.link(opacity, mix.inputs[0])
    n.link(n.add("ShaderNodeBsdfTransparent").outputs[0], mix.inputs[1])
    n.link(light.outputs[0], mix.inputs[2])
    n.link(mix.outputs[0], n.add("ShaderNodeOutputMaterial").inputs["Surface"])


# ---------------------------------------------------------------- explosion

def build_explosion(frames):
    """A fireball made of one volume: hot and white at first, then torn into orange fire, then thinning smoke."""
    material, n = new_material("Fireball")
    ball = sphere_mesh("Fireball", 48, 24)
    new_object("Fireball", ball, material).scale = (1.72,) * 3

    t = n.progress(frames)
    left = n.math("SUBTRACT", 1.0, t)
    # Bursts out, then slows down.
    size = n.math("ADD", n.math("MULTIPLY", n.math("SUBTRACT", 1.0, n.math("POWER", left, 7.0)), 1.0), n.math("ADD", n.math("MULTIPLY", t, 0.12), 0.14))
    position = n.add("ShaderNodeNewGeometry").outputs["Position"]
    distance = n.vector("LENGTH", position, output="Value")
    direction = n.vector("NORMALIZE", position)

    # Some directions reach further than others.
    reach = n.noise(direction, 3.2, 4)
    spikes = n.math("ADD", n.math("MULTIPLY", n.math("SUBTRACT", reach, 0.5), 2 * SPIKES), 1.0)
    relative = n.math("DIVIDE", distance, n.math("MULTIPLY", size, spikes))

    # The turbulence is carried outward with the blast and keeps churning.
    carried = n.vector("SCALE", position, n.math("DIVIDE", 1.0, n.math("ADD", n.math("MULTIPLY", size, 0.8), 0.2)))
    churn = n.noise(carried, 2.9, 10, w=n.math("MULTIPLY", t, 1.4), roughness=0.6)
    lumps = n.math("MULTIPLY", n.math("SUBTRACT", churn, 0.5), 2.0)

    fading = n.math("MULTIPLY", n.math("POWER", t, 2.2), 1.5)
    hollow = n.math("MULTIPLY", n.math("SUBTRACT", 1.0, n.math("MULTIPLY", relative, 1.3), clamp=True), n.math("MULTIPLY", t, 0.9))
    body = n.math("SUBTRACT", n.math("ADD", n.math("MULTIPLY", lumps, 2.2), 0.8), n.math("POWER", relative, 3.0))
    shape = n.math("SUBTRACT", n.math("SUBTRACT", body, fading), hollow)
    density = n.math("MULTIPLY", n.math("MULTIPLY", shape, 2.6, clamp=True), n.math("DIVIDE", SMOKE_DENSITY, n.math("ADD", size, 0.15)))

    # Fire glows in the cracks between lumps of soot. The cracks are where a second noise crosses its middle value.
    second = n.noise(n.vector("ADD", carried, (7.3, 1.9, 4.1)), 2.3, 8, w=n.math("MULTIPLY", t, 1.9), roughness=0.58)
    cracks = n.math("SUBTRACT", 1.0, n.math("MULTIPLY", n.math("ABSOLUTE", n.math("SUBTRACT", second, 0.5)), 9.0), clamp=True)
    burning = n.math("SUBTRACT", 1.0, n.math("MULTIPLY", t, 1.7), clamp=True)
    core = n.math("SUBTRACT", 1.0, n.math("MULTIPLY", relative, 0.85), clamp=True)
    start = n.math("SUBTRACT", 1.0, n.math("MULTIPLY", t, 7.0), clamp=True)
    heat = n.math("ADD", n.math("MULTIPLY", cracks, n.math("ADD", n.math("MULTIPLY", core, 0.5), 0.5)), start, clamp=True)
    heat = n.math("MULTIPLY", heat, n.math("ADD", n.math("MULTIPLY", burning, 0.75), n.math("MULTIPLY", n.math("SUBTRACT", 1.0, n.math("MULTIPLY", t, 1.2), clamp=True), 0.25)))
    hottest = n.math("ADD", n.math("MULTIPLY", n.math("POWER", left, 9.0), FIRST_TEMPERATURE - LAST_TEMPERATURE), LAST_TEMPERATURE)
    color = n.add("ShaderNodeBlackbody")
    n.link(n.math("ADD", n.math("MULTIPLY", heat, n.math("SUBTRACT", hottest, 1000.0)), 1000.0), color.inputs[0])
    fire = n.math("MULTIPLY", n.math("POWER", heat, 1.7), n.math("MULTIPLY", FIRE_BRIGHTNESS, n.math("MULTIPLY", density, 0.14)))

    absorb = n.add("ShaderNodeVolumeAbsorption")
    absorb.inputs["Color"].default_value = (*SMOKE_COLOR, 1)
    n.link(density, absorb.inputs["Density"])
    scatter = n.add("ShaderNodeVolumeScatter")
    scatter.inputs["Color"].default_value = (*SMOKE_COLOR, 1)
    n.link(density, scatter.inputs["Density"])
    glow = n.add("ShaderNodeEmission")
    n.link(color.outputs[0], glow.inputs["Color"])
    n.link(fire, glow.inputs["Strength"])
    smoke = n.add("ShaderNodeAddShader")
    n.link(absorb.outputs[0], smoke.inputs[0])
    n.link(scatter.outputs[0], smoke.inputs[1])
    everything = n.add("ShaderNodeAddShader")
    n.link(smoke.outputs[0], everything.inputs[0])
    n.link(glow.outputs[0], everything.inputs[1])
    n.link(everything.outputs[0], n.add("ShaderNodeOutputMaterial").inputs["Volume"])

    sun = bpy.data.lights.new("Sun", "SUN")
    sun.energy = 3
    new_object("Sun", sun).rotation_euler = (math.radians(35), math.radians(25), 0)
    add_camera(9.0, 8.0, 1.68)


# ---------------------------------------------------------------- rendering

def set_if_present(owner, name, value):
    """Some settings only exist in some Blender versions."""
    if hasattr(owner, name):
        try:
            setattr(owner, name, value)
        except (TypeError, ValueError, AttributeError) as error:
            print("Skipped", name, error)


def use_gpu(scene):
    preferences = bpy.context.preferences.addons["cycles"].preferences
    for kind in ("OPTIX", "CUDA", "HIP", "METAL", "ONEAPI"):
        try:
            preferences.compute_device_type = kind
            preferences.get_devices()
        except (TypeError, RuntimeError):
            continue
        if any(device.type == kind for device in preferences.devices):
            for device in preferences.devices:
                device.use = device.type == kind
            scene.cycles.device = "GPU"
            print("Rendering on the graphics card with", kind)
            return
    print("No supported graphics card found, rendering on the processor")


def configure(size, samples, frames):
    scene = bpy.context.scene
    scene.render.engine = "CYCLES"
    use_gpu(scene)
    scene.frame_start = 0
    scene.frame_end = frames - 1
    scene.render.fps = 16
    scene.render.resolution_x = size
    scene.render.resolution_y = size
    scene.render.resolution_percentage = 100
    scene.render.film_transparent = True
    scene.render.image_settings.file_format = "PNG"
    scene.render.image_settings.color_mode = "RGBA"
    scene.render.image_settings.color_depth = "8"
    scene.view_settings.view_transform = "Standard"
    scene.view_settings.look = "None"
    if scene.world is None:
        scene.world = bpy.data.worlds.new("World")
    scene.world.color = (0, 0, 0)
    cycles = scene.cycles
    cycles.samples = samples
    cycles.use_denoising = True
    cycles.use_adaptive_sampling = True
    # Light crosses every glass shell twice, or more often if it circles the black hole.
    for name in ("max_bounces", "transmission_bounces", "transparent_max_bounces"):
        set_if_present(cycles, name, 512)
    set_if_present(cycles, "volume_bounces", 1)
    set_if_present(cycles, "film_transparent_glass", True)
    set_if_present(cycles, "blur_glossy", 0.0)
    set_if_present(cycles, "volume_step_rate", 0.4)
    set_if_present(cycles, "volume_max_steps", 1024)


def load_picture(path):
    image = bpy.data.images.load(path)
    width, height = image.size
    pixels = np.empty(width * height * 4, dtype=np.float32)
    image.pixels.foreach_get(pixels)
    bpy.data.images.remove(image)
    return pixels.reshape(height, width, 4)[::-1]


def save_picture(pixels, path):
    height, width = pixels.shape[:2]
    image = bpy.data.images.new("sheet", width, height, alpha=True)
    image.pixels.foreach_set(np.ascontiguousarray(pixels[::-1], dtype=np.float32).ravel())
    image.filepath_raw = path
    image.file_format = "PNG"
    image.save()
    bpy.data.images.remove(image)


def blur(pixels, sigma):
    reach = int(sigma * 3) + 1
    kernel = np.exp(-0.5 * (np.arange(-reach, reach + 1) / sigma) ** 2)
    kernel /= kernel.sum()
    for axis in (0, 1):
        pixels = np.apply_along_axis(lambda line: np.convolve(line, kernel, mode="same"), axis, pixels)
    return pixels


def finish(pixels, effect, progress):
    """Adds a glow around bright parts, and the first flash of the explosion."""
    size = pixels.shape[0]
    alpha = pixels[..., 3:4]
    # Remove lone specks: keep faint pixels only where their surroundings are visible too.
    alpha = np.where((alpha < 0.25) & (blur(alpha, 1.5) < 0.05), 0.0, alpha)
    light = pixels[..., :3] * alpha
    bright = np.clip(light - 0.45, 0, None)
    glow = blur(bright, size * 0.012) * 0.5 + blur(bright, size * 0.045) * 0.55
    if effect == "explosion":
        axis = (np.arange(size) + 0.5) / size * 2 - 1
        distance = np.hypot(axis[:, None], axis[None, :])[..., None]
        strength = max(0.0, 1 - progress / 0.11) ** 1.5
        flash = strength * np.exp(-(distance / (0.16 + 1.9 * progress)) ** 2) * 1.6
        # Fade before the edge of the picture, so its square shape never shows.
        glow = glow + flash * np.array([0.86, 0.93, 1.0]) * np.clip((1 - distance) * 4, 0, 1)
    light = 1 - (1 - np.clip(light, 0, 1)) * np.exp(-glow)
    alpha = np.maximum(1 - (1 - alpha) * np.exp(-glow.max(axis=2, keepdims=True)), light.max(axis=2, keepdims=True))
    return np.concatenate([np.divide(light, alpha, out=np.zeros_like(light), where=alpha > 1e-4), alpha], axis=2).clip(0, 1)


def render(effect, frames, size, folder):
    pictures = {}
    for frame in frames:
        start = time.time()
        bpy.context.scene.frame_set(frame)
        path = os.path.join(folder, "%s_%03d.png" % (effect, frame))
        bpy.context.scene.render.filepath = path
        bpy.ops.render.render(write_still=True)
        total = SHEETS[effect]["columns"] * SHEETS[effect]["rows"]
        pictures[frame] = finish(load_picture(path), effect, frame / total)
        print("Rendered frame %d in %.1f seconds" % (frame, time.time() - start), flush=True)
    return pictures


def main():
    arguments = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    parser = argparse.ArgumentParser(prog="effects.py")
    parser.add_argument("effect", choices=sorted(SHEETS))
    parser.add_argument("--open", action="store_true", help="only build the scene")
    parser.add_argument("--samples", type=int)
    parser.add_argument("--size", type=int, default=384, help="width of one frame in pixels")
    parser.add_argument("--frames", type=int, nargs="+", help="render only these frames, as separate pictures")
    parser.add_argument("--out", default=TEXTURES, help="folder for the result")
    options = parser.parse_args(arguments)

    layout = SHEETS[options.effect]
    count = layout["columns"] * layout["rows"]
    bpy.ops.wm.read_factory_settings(use_empty=True)
    {"black_hole": build_black_hole, "explosion": build_explosion}[options.effect](count)
    configure(options.size, options.samples or layout["samples"], count)
    if options.open:
        return

    os.makedirs(options.out, exist_ok=True)
    with tempfile.TemporaryDirectory() as folder:
        pictures = render(options.effect, options.frames or range(count), options.size, folder)
    if options.frames:
        for frame, picture in pictures.items():
            save_picture(picture, os.path.join(options.out, "%s_%03d.png" % (options.effect, frame)))
        return
    size = options.size
    sheet = np.zeros((layout["rows"] * size, layout["columns"] * size, 4), dtype=np.float32)
    for frame, picture in pictures.items():
        row, column = divmod(frame, layout["columns"])
        sheet[row * size:(row + 1) * size, column * size:(column + 1) * size] = picture
    path = os.path.join(options.out, options.effect + ".png")
    save_picture(sheet, path)
    print("Saved", path)


main()

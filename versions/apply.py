"""Prepare the source tree for one Minecraft version: python3 versions/apply.py 1.20.1
The checked-in code targets 1.21.1; other versions get small patches. Run on a clean checkout."""
import sys, re, json, urllib.request, urllib.parse
mc = sys.argv[1]
ver = tuple(int(x) for x in mc.split('.'))
def get(url):
    req = urllib.request.Request(url, headers={'User-Agent': 'snowtimmyyt-tech/vibeclient'})
    return json.load(urllib.request.urlopen(req, timeout=60))
yarn = get(f'https://meta.fabricmc.net/v2/versions/yarn/{mc}')[0]['version']
q = urllib.parse.urlencode({'game_versions': json.dumps([mc]), 'loaders': '["fabric"]'})
apis = get(f'https://api.modrinth.com/v2/project/P7dR8mSH/version?{q}')
api = next((a for a in apis if a['version_type'] == 'release'), apis[0])['version_number']
java = 17 if ver < (1, 20, 5) else 21
print(mc, yarn, api, java)
def sub(path, old, new):
    s = open(path).read()
    assert s.count(old) == 1, (mc, path, old)
    open(path, 'w').write(s.replace(old, new))
p = 'gradle.properties'
s = open(p).read()
for k, v in {'minecraft_version': mc, 'yarn_mappings': yarn, 'fabric_version': api}.items():
    s = re.sub(rf'(?m)^{k}=.*$', f'{k}={v}', s)
open(p, 'w').write(s)
m = 'src/main/resources/fabric.mod.json'
sub(m, '"minecraft": "1.21.1"', f'"minecraft": "{mc}"')
sub(m, '"java": ">=21"', f'"java": ">={java}"')
if java == 17:
    b = 'build.gradle'
    t = open(b).read()
    open(b, 'w').write(t.replace('options.release = 21', 'options.release = 17').replace('VERSION_21', 'VERSION_17'))
    sub('src/main/resources/vibeclient.mixins.json', 'JAVA_21', 'JAVA_17')
F = 'src/main/java/dev/vibe/client/fabric/'
menu, test, main = F + 'ModMenuScreen.java', F + 'SelfTest.java', F + 'VibeClient.java'
if ver <= (1, 20, 2):
    sub(test, 'WorldPresets::createDemoOptions, mc.currentScreen);', 'WorldPresets::createDemoOptions);')
if ver <= (1, 20, 1):
    sub(menu, 'mouseScrolled(double mx, double my, double horizontal, double vertical)', 'mouseScrolled(double mx, double my, double vertical)')
if ver >= (1, 21, 2):
    sub(test, 'new GameRules()', 'new GameRules(net.minecraft.resource.featuretoggle.FeatureFlags.DEFAULT_ENABLED_FEATURES)')
    x = F + 'mixin/GameRendererMixin.java'
    sub(x, 'CallbackInfoReturnable<Double>', 'CallbackInfoReturnable<Float>')
    sub(x, 'Zoom.apply(cir.getReturnValue())', '(float) Zoom.apply(cir.getReturnValue())')
if ver >= (1, 21, 5):
    f = F + 'Modules.java'
    s = open(f).read()
    open(f, 'w').write(s.replace('.prevX', '.lastX').replace('.prevZ', '.lastZ'))
if ver >= (1, 21, 6):
    for f in (main, menu):
        s = open(f).read()
        s = s.replace('.push();', '.pushMatrix();').replace('.pop();', '.popMatrix();')
        s = re.sub(r'\.translate\((.+), 0\);', r'.translate((float) (\1));', s) if False else s
        open(f, 'w').write(s)
    sub(main, 'matrices.translate(c.x * ctx.getScaledWindowWidth(), c.y * ctx.getScaledWindowHeight(), 0);', 'matrices.translate((float) (c.x * ctx.getScaledWindowWidth()), (float) (c.y * ctx.getScaledWindowHeight()));')
    sub(main, 'matrices.scale((float) c.scale, (float) c.scale, 1);', 'matrices.scale((float) c.scale, (float) c.scale);')
    sub(menu, 'mat.translate(cx + cw / 2f - 14, cy + 11 + bob, 0);', 'mat.translate(cx + cw / 2f - 14, cy + 11 + bob);')
    sub(menu, 'mat.scale(1.75f, 1.75f, 1);', 'mat.scale(1.75f, 1.75f);')
if ver >= (1, 21, 6):
    sub(test, 'name + ".png", mc.getFramebuffer()', 'mc.getFramebuffer()')
if ver >= (1, 21, 9):
    sub('build.gradle', "version '1.10.5'", "version '1.13.6'" if ver >= (1, 21, 11) else "version '1.11.8'")
    if ver >= (1, 21, 11):
        w = 'gradle/wrapper/gradle-wrapper.properties'
        t = open(w).read()
        open(w, 'w').write(re.sub(r'gradle-[0-9.]+-(bin|all)', 'gradle-9.2.0-bin', t))
    sub(main, 'sender.getId()', 'sender.id()')
    sub(main, 'InputUtil.isKeyPressed(mc.getWindow().getHandle(), c.key)', 'InputUtil.isKeyPressed(mc.getWindow(), c.key)')
    ident = 'net.minecraft.util.Identifier.of("vibeclient", "main")'
    sub(main, 'GLFW.GLFW_KEY_RIGHT_SHIFT, "VIBECLIENT"));', f'GLFW.GLFW_KEY_RIGHT_SHIFT, KeyBinding.Category.create({ident})));')
    e = F + 'Effects.java'
    sub(e, 'world.isClient &&', 'world.isClient() &&')
    sub(e, 'e.getWorld() != mc.world', 'e.getEntityWorld() != mc.world')
    for sig in ('public boolean mouseClicked(double', 'public boolean charTyped(char', 'public boolean keyPressed(int'):
        sub(menu, '@Override\n    ' + sig, sig)
    sub(menu, 'return super.keyPressed(keyCode, scanCode, modifiers);', 'return super.keyPressed(new net.minecraft.client.input.KeyInput(keyCode, scanCode, modifiers));')
    sub(menu, '    @Override\n    public void removed() {', '''    @Override
    public boolean mouseClicked(net.minecraft.client.gui.Click click, boolean doubled) {
        return mouseClicked(click.x(), click.y(), click.button());
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyInput in) {
        return keyPressed(in.key(), in.scancode(), in.modifiers());
    }

    @Override
    public boolean charTyped(net.minecraft.client.input.CharInput in) {
        int cp = in.codepoint();
        return Character.isBmpCodePoint(cp) && charTyped((char) cp, 0);
    }

    @Override
    public void removed() {''')
sky = F + 'mixin/SkyMixin.java'
if (1, 21, 2) <= ver < (1, 21, 11):
    sub(sky, 'CallbackInfoReturnable<Vec3d>', 'CallbackInfoReturnable<Integer>')
    sub(sky, 'new Vec3d((c >> 16 & 255) / 255.0, (c >> 8 & 255) / 255.0, (c & 255) / 255.0)', '0xFF000000 | c')
if ver >= (1, 21, 11):
    import os
    os.remove(sky)
    sub('src/main/resources/vibeclient.mixins.json', ', "SkyMixin"', '')
    sub('build.gradle', "vmArg '-Dvibeclient.selftest=true'", "vmArg '-Dvibeclient.selftest=true'; vmArg '-Dvibeclient.skyhook=false'")
if ver >= (1, 21, 9):
    hs = F + 'HudStudioScreen.java'
    sub(hs, '@Override\n    public boolean mouseClicked(double', 'public boolean mouseClicked(double')
    sub(hs, '    @Override\n    public void removed() {', '''    @Override
    public boolean mouseClicked(net.minecraft.client.gui.Click click, boolean doubled) {
        return mouseClicked(click.x(), click.y(), click.button());
    }

    @Override
    public void removed() {''')
if ver >= (1, 21, 11):
    sub(test, 'import net.minecraft.world.GameRules;', 'import net.minecraft.world.rule.GameRules;')
if ver >= (1, 21, 11):
    import glob
    for f in glob.glob(F + '*.java'):
        s = open(f).read()
        open(f, 'w').write(s.replace('PositionedSoundInstance.master(', 'PositionedSoundInstance.ui('))
if ver >= (1, 21, 5):
    sub(F + 'Extras.java', 'getInventory().selectedSlot = slot;', 'getInventory().setSelectedSlot(slot);')

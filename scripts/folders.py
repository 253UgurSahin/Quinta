"""Where everything is: the resources of the mod, the previews and Minecraft's own textures."""
import glob, os, zipfile
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
PROJECT = os.path.dirname(HERE)
JAVA = os.path.join(PROJECT, 'src', 'main', 'java')
RESOURCES = os.path.join(PROJECT, 'src', 'main', 'resources', '')


def text_file(path):
    """Opens a file to write in it. The result is the same on Windows, Mac and Linux."""
    return open(path, 'w', encoding='utf-8', newline='\n')


def save_preview(image, name):
    """Saves what a painter wants to show in scripts/out. Git leaves that folder alone."""
    folder = os.path.join(HERE, 'out')
    os.makedirs(folder, exist_ok=True)
    path = os.path.join(folder, name + '.png')
    image.convert('RGB').save(path)
    print(path)


def minecraft(texture):
    """One of Minecraft's own textures, such as block/stone, or None. They are in the game that the first build of the mod downloads."""
    jars = glob.glob(os.path.join(PROJECT, '.gradle', 'mavenizer', 'repo', 'net', 'minecraft', 'client-extra', '*', '*.jar'))
    if not jars:
        raise SystemExit("The previews also show some of Minecraft's own textures. Build the mod once to get them: gradlew build")
    with zipfile.ZipFile(jars[0]) as jar:
        name = f'assets/minecraft/textures/{texture}.png'
        if name not in jar.namelist():
            return None
        with jar.open(name) as file:
            return Image.open(file).convert('RGBA')

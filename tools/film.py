"""Turns the pictures of the film scene into docs/demo.gif: python tools/playtest.py film, then python tools/film.py (needs ffmpeg)"""
import os, subprocess
os.chdir(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))); os.makedirs('docs', exist_ok=True)
subprocess.run(['ffmpeg', '-v', 'error', '-y', '-framerate', '10', '-i', 'build/run/film/screenshots/f%04d.png', '-vf', 'fps=10,scale=640:-1:flags=lanczos,tpad=stop_mode=clone:stop_duration=1.5,split[a][b];[a]palettegen=max_colors=128[p];[b][p]paletteuse=dither=none:diff_mode=rectangle', 'docs/demo.gif'], check=True)
print('docs/demo.gif', round(os.path.getsize('docs/demo.gif') / 1e6, 1), 'MB')

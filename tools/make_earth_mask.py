#!/usr/bin/env python3
"""Builds assets/zmf_omniverse/earthdna/landmask_720x360.png (0.5 deg land fraction, 0-255)
from the MIT-licensed global-land-mask package (NOAA GLOBE 1 km derived). pip install global-land-mask pillow numpy"""
import numpy as np, os
from PIL import Image
from global_land_mask import globe
W, H, S = 720, 360, 6   # 6x6 sub-samples per 0.5 deg cell
lat = 90 - (np.arange(H * S) + 0.5) * (180 / (H * S))
lon = -180 + (np.arange(W * S) + 0.5) * (360 / (W * S))
LON, LAT = np.meshgrid(lon, lat)
m = globe.is_land(LAT, LON).astype(np.float32)
frac = m.reshape(H, S, W, S).mean(axis=(1, 3))
out = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/assets/zmf_omniverse/earthdna/landmask_720x360.png')
os.makedirs(os.path.dirname(out), exist_ok=True)
g8 = (frac * 255).round().astype(np.uint8); Image.fromarray(np.stack([g8, g8, g8], -1), 'RGB').save(out)  # RGB: avoids gray gamma conversion in Java ImageIO
print('land fraction', frac.mean(), '->', out)

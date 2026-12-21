"""Compare the streaming popup texture against independent scalar, full-kernel samples."""
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

from test_glass_blur import ROOT


class MenuFieldTest(unittest.TestCase):
    @unittest.skipUnless(shutil.which("clang++"), "Needs clang++ with _Float16")
    def test_fp16_rows_and_padding(self):
        with tempfile.TemporaryDirectory() as directory:
            exe = Path(directory) / "field"
            subprocess.run(["clang++", "-std=c++17", "-O2", "-fno-fast-math", "-ffp-contract=off",
                            "-DLIQUID_MENU_STANDALONE", "-I", str(ROOT.parents[2] / "jni"),
                            "-x", "c++", "-", "-o", str(exe)], input=r"""
#include "glasmio_menu_sdf.cpp"
#include <cassert>
int main() {
    for (int r : {1, 3, 7, 16}) for (int w : {2, 8, 13, 27}) {
        int h=75, stride=4*w+8;
        float g[]={3, 8, 40, 80, w==8 ? 45.f : 6.f, w==8 ? 45.f : 8.f,
                   -4, 19, 26, 26, 13, 13, 6, w==2 ? 0.f : 1.f};
        RoundedField a(g), b(g+6);
        float weights[17];
        for (int i=0;i<=r;i++) weights[i]=std::exp(-i*i/12.f)*.16f;
        std::vector<_Float16> pixels(h*stride,-99);
        liquid_menu_sdf_render(g,-3.25f,-5.f,2.f,w,h,weights,r,pixels.data(),stride*2);
        auto sum = [&](auto value) {
            float v=value(0)*weights[0];
            for(int i=1;i<=r;i++) v+=(value(-i)+value(i))*weights[i];
            return v;
        };
        for(int y=0;y<h;y++) {
            for(int x=0;x<w;x++) {
                float expected[4]={0,0,0,1};
                for(int c=0;c<3;c++) expected[c]=sum([&](int dy) {
                    return sum([&](int dx) {
                        Sample p=sample(a,b,g[13]!=0,g[12],-3.25f+(x+dx)*2.f,-5.f+(y+dy)*2.f);
                        return c==0 ? p.distance : c==1 ? p.nx : p.ny;
                    });
                });
                float len=std::sqrt(expected[1]*expected[1]+expected[2]*expected[2]);
                for(int c=1;c<=2;c++) expected[c]=len>1e-6f ? expected[c]/len : 0.f;
                for(int c=0;c<4;c++) assert(pixels[y*stride+x*4+c]==(_Float16)expected[c]);
            }
            for(int i=4*w;i<stride;i++) assert(pixels[y*stride+i]==-99);
        }
    }
}
""", text=True, check=True)
            subprocess.run([str(exe)], cwd=directory, check=True)

"""Render Figure 5 from the public, sanitized evidence CSV files."""
from pathlib import Path
import csv,json,html
base=Path(__file__).resolve().parents[1]
d=base/'evidence/05-endurance-test'
samples=list(csv.DictReader((d/'process-samples.csv').open(encoding='utf8')))
al=list(csv.DictReader((d/'al-events.csv').open(encoding='utf8')))
stages=[json.loads(x) for x in (d/'stages.jsonl').read_text(encoding='utf8').splitlines()]
origin=next(x['wall'] for x in stages if x['name']=='world-entered')
mins=lambda t:(float(t)-origin)/60
points=[mins(x['wall']) for x in samples]+[mins(x['timestamp']) for x in al]+[mins(x['wall']) for x in stages if x['name'].startswith('reload')]
lo=min(0,min(points));hi=max(points); left=85;right=910
X=lambda t:left+(t-lo)/(hi-lo)*(right-left)
s=['<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 960 620" role="img" aria-label="Process samples and audio events">','<rect width="960" height="620" fill="#fff"/>']
def line(x,y,a,b,c='#cbd5e1',w=1):
 s.append(f'<line x1="{x:.2f}" y1="{y:.2f}" x2="{a:.2f}" y2="{b:.2f}" stroke="{c}" stroke-width="{w}"/>')
def text(x,y,t,c='#334155',size=13,anchor='start'):
 s.append(f'<text x="{x:.2f}" y="{y:.2f}" fill="{c}" font-family="sans-serif" font-size="{size}" text-anchor="{anchor}">{html.escape(str(t))}</text>')
text(30,28,'AUDIO-02.10 retry · process samples and Java AL calls',size=19)
for y0,y1,low,high,label,fields in [(55,240,0,4,'Memory (GiB)',[('rss','#2563eb'),('private','#dc2626')]),(290,400,65,85,'OS threads (axis 65–85)',[('os_threads','#7c3aed')])]:
 Y=lambda v:y1-(v-low)/(high-low)*(y1-y0)
 text(left,y0-8,label)
 for v in range(low,high+1,1 if low==0 else 5):
  y=Y(v);line(left,y,right,y);text(left-8,y+4,v,anchor='end')
 for field,color in fields:
  vals=[(X(mins(r['wall'])),Y(float(r[field])/(2**30 if low==0 else 1))) for r in samples]
  s.append('<polyline fill="none" stroke="'+color+'" stroke-width="2" points="'+' '.join(f'{x:.2f},{y:.2f}' for x,y in vals)+'"/>')
  for x,y in vals:s.append(f'<circle cx="{x:.2f}" cy="{y:.2f}" r="2.5" fill="{color}"/>')
text(90,262,'Blue: RSS   Red: private bytes   Purple: OS thread count')
text(left,432,'Event markers (Java calls and recorded stage ends)')
for y,label in [(455,'AL create'),(480,'AL destroy'),(505,'Reload stage')]:
 line(left,y,right,y);text(left-8,y+4,label,anchor='end',size=11)
for r in al:
 if r['event_phase']!='ENTER':continue
 y=455 if '.create' in r['operation'] else 480
 x=X(mins(r['timestamp']));line(x,y-7,x,y+7,'#0f766e',2)
for r in stages:
 if r['name'].startswith('reload'):
  x=X(mins(r['wall']));line(x,498,x,512,'#ea580c',2)
for v in range(0,61,10):
 x=X(v);line(x,520,x,526);text(x,542,v,anchor='middle')
text(500,565,'Minutes from world-entered',anchor='middle')
text(85,595,'Samples are intermittent. Closely spaced events overlap; see CSV for exact times.',size=12)
s.append('</svg>')
(Path(__file__).parent/'05-endurance.svg').write_text('\n'.join(s)+'\n',encoding='utf8')

# The Chinese edition uses the same geometry and values.
svg='\n'.join(globals()['s'])+'\n'
labels={
 'AUDIO-02.10 retry · process samples and Java AL calls':'AUDIO-02.10 复测 · 进程采样与 Java AL 调用',
 'Memory (GiB)':'内存（GiB）',
 'OS threads (axis 65–85)':'操作系统线程数（坐标轴 65–85）',
 'Blue: RSS   Red: private bytes   Purple: OS thread count':'蓝：RSS   红：私有字节   紫：操作系统线程数',
 'Event markers (Java calls and recorded stage ends)':'事件标记（Java 调用和记录的阶段结束）',
 'AL create':'AL 创建','AL destroy':'AL 销毁','Reload stage':'重载阶段',
 'Minutes from world-entered':'进入世界后的分钟数',
 'Samples are intermittent. Closely spaced events overlap; see CSV for exact times.':'采样间断。时间接近的事件可能重叠，精确时间见 CSV。',
 'Process samples and audio events':'进程采样与音频事件'
}
for en,zh in labels.items(): svg=svg.replace(html.escape(en),html.escape(zh))
(Path(__file__).parent/'05-endurance.zh-CN.svg').write_text(svg,encoding='utf8')

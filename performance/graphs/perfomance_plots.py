from pathlib import Path
import argparse
from statistics import median
import re
import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt
from matplotlib.ticker import FixedLocator, FuncFormatter, MaxNLocator
import numpy as np

parser = argparse.ArgumentParser(description="Графики замеров PostgreSQL в Tonight")
parser.add_argument("--logs", type=Path, default=Path("performance"))
parser.add_argument("--output", type=Path, default=Path("performance/graphs"))
args = parser.parse_args()
repo = args.logs
out = args.output
out.mkdir(parents=True, exist_ok=True)

def stages(path, before, after):
    raw = path.read_text()
    first, second = raw.split(before, 1)[1].split(after, 1)
    return first, second

def times(text):
    return [float(x) for x in re.findall(r'Execution Time: ([\d.]+) ms', text)]

def buffers(text):
    return [int(re.search(r'^   Buffers: shared hit=(\d+)', block, re.M).group(1))
            for block in re.split(r'Execution Time: [\d.]+ ms', text)[:-1]]

def wal(text):
    return [int(x) for x in re.findall(r'^   WAL: .*?bytes=(\d+)', text, re.M)]

read_data = []
for name, expected in [('01_city_activities', 1), ('02_user_registrations', 5), ('03_activity_participants', 5)]:
    blocks = stages(repo / f'explain_{name}.txt',
                    '=== ДО ДОБАВЛЕНИЯ ИНДЕКСА ===',
                    '=== ПОСЛЕ ДОБАВЛЕНИЯ ИНДЕКСА ===')
    data = [(times(block), buffers(block)) for block in blocks]
    assert all(len(t) == len(b) == expected for t, b in data), data
    read_data.append(data)

write_blocks = stages(repo / 'explain_04_index_write_cost.txt',
                     '=== ВСТАВКА С ТЕКУЩИМИ ИНДЕКСАМИ ===',
                     '=== ВСТАВКА С ДОПОЛНИТЕЛЬНЫМИ ИНДЕКСАМИ ===')
write_data = [(times(block), wal(block)) for block in write_blocks]
assert all(len(t) == len(w) == 10 for t, w in write_data)
read_time = [[median(read_data[i][j][0]) for i in range(3)] for j in range(2)]
read_buf = [[median(read_data[i][j][1]) for i in range(3)] for j in range(2)]
write_time = [[median(write_data[j][0][i::2]) for i in range(2)] for j in range(2)]
write_wal = [[median(write_data[j][1][i::2])/1e6 for i in range(2)] for j in range(2)]
print(read_time,read_buf,write_time,write_wal)

plt.rcParams.update({
    'font.family': 'DejaVu Sans',
    'font.size': 13,
    'text.color': '#17263A',
    'axes.labelcolor': '#17263A',
    'xtick.color': '#17263A',
    'ytick.color': '#17263A',
    'axes.edgecolor': '#CCD8E0',
    'figure.facecolor': 'white',
    'axes.facecolor': 'white',
    'pdf.fonttype': 42,
})
BEFORE='#8194A6'
AFTER='#146A83'
GRID='#E2E9ED'
INK='#17263A'
MUTED='#52687A'
read_labels = ['Встречи в городе', 'Участие пользователя', 'Участники встречи']

def ru(value, digits):
    return f'{value:,.{digits}f}'.replace(',', '\u00a0').replace('.', ',')

def setup(title, subtitle, note):
    fig, ax = plt.subplots(figsize=(11.5, 6.4))
    fig.subplots_adjust(left=.26, right=.95, top=.75, bottom=.22)
    fig.text(.055,.92,title,fontsize=23,fontweight='bold',color=INK)
    fig.text(.055,.855,subtitle,fontsize=12,color=MUTED)
    fig.text(.055,.06,note,fontsize=10,color=MUTED,linespacing=1.5)
    for spine in ['top','right','left']:
        ax.spines[spine].set_visible(False)
    ax.tick_params(axis='y',length=0,pad=12)
    return fig,ax

def log_chart(values, title, subtitle, note, ticks, bounds, xlabel, decimals):
    fig,ax=setup(title,subtitle,note)
    fig.subplots_adjust(bottom=.27)
    y=np.arange(3)
    before,after=values
    ax.set_xscale('log')
    ax.set_xlim(bounds)
    ax.set_ylim(2.6,-.6)
    ax.set_yticks(y,read_labels)
    ax.xaxis.set_major_locator(FixedLocator(ticks))
    ax.xaxis.set_major_formatter(FuncFormatter(lambda value,pos: ru(value, max(0, -int(np.floor(np.log10(value)))) if value<1 else 0)))
    ax.minorticks_off()
    ax.grid(axis='x',color=GRID)
    ax.set_axisbelow(True)
    ax.set_xlabel(xlabel,labelpad=13,fontsize=12)
    ax.hlines(y,np.minimum(before,after),np.maximum(before,after),color='#CDD8E0',linewidth=2,zorder=2)
    ax.scatter(before,y-.065,s=115,color=BEFORE,label='До индекса',zorder=4)
    ax.scatter(after,y+.065,s=115,color=AFTER,label='После индекса',zorder=4)
    for i,(b,a) in enumerate(zip(before,after)):
        ax.annotate(ru(b,decimals),(b,i-.065),xytext=(0,12),textcoords='offset points',ha='center',color=INK,fontweight='bold',fontsize=12)
        ax.annotate(ru(a,decimals),(a,i+.065),xytext=(0,-22),textcoords='offset points',ha='center',color=AFTER,fontweight='bold',fontsize=12)
    handles, labels=ax.get_legend_handles_labels()
    fig.legend(handles,labels,ncol=2,loc='upper right',bbox_to_anchor=(.96,.82),frameon=False,fontsize=11)
    return fig

def write_chart(values, title, subtitle, note, ylabel, digits, ymax):
    fig,ax=setup(title,subtitle,note)
    fig.subplots_adjust(left=.13,right=.95,top=.75,bottom=.22)
    x=np.arange(2)
    before,after=values
    ax.grid(axis='y',color=GRID)
    ax.set_axisbelow(True)
    ax.spines['left'].set_visible(True)
    ax.tick_params(axis='y',pad=6)
    bars1=ax.bar(x-.18,before,width=.32,color=BEFORE,label='Штатные индексы')
    bars2=ax.bar(x+.18,after,width=.32,color=AFTER,label='С дополнительными')
    ax.set_xticks(x,['Вставка встреч','Вставка участия'])
    ax.set_ylim(0,ymax)
    ax.yaxis.set_major_locator(MaxNLocator(nbins=5,integer=False))
    ax.yaxis.set_major_formatter(FuncFormatter(lambda value,pos: ru(value,0 if value.is_integer() else 1)))
    ax.set_ylabel(ylabel,labelpad=11,fontsize=12)
    for group,color in [(bars1,INK),(bars2,AFTER)]:
        for b in group:
            ax.annotate(ru(b.get_height(),digits),(b.get_x()+b.get_width()/2,b.get_height()),
                        xytext=(0,5),textcoords='offset points',ha='center',color=color,
                        fontsize=12,fontweight='bold')
    for i,(b,a) in enumerate(zip(before,after)):
        ax.text(x[i], max(a,b)+ymax*.105, f'+{ru((a/b-1)*100,1)}%',
                ha='center',color=AFTER,fontsize=13,fontweight='bold')
    handles, labels=ax.get_legend_handles_labels()
    fig.legend(handles,labels,ncol=2,loc='upper right',bbox_to_anchor=(.96,.82),frameon=False,fontsize=11)
    return fig

figures = [
    ('graph_01_read_time',log_chart(read_time,
        'Время выполнения запросов',
        'EXPLAIN ANALYZE  •  один прогретый замер и медианы пяти повторов',
        'Источник: performance/explain_01–03_*.txt. Запрос 1 — один прогретый замер; запросы 2 и 3 — медианы.\nЛогарифмическая шкала. Встреча в запросе 3 имела только двух подтверждённых участников.',
        [.01,.1,1,10],(.0075,13),'Время, мс (логарифмическая шкала)',3)),
    ('graph_02_buffers',log_chart(read_buf,
        'Обращения к буферному кэшу PostgreSQL',
        'Buffers: shared hit  •  верхний узел фактического плана',
        'Источник: performance/explain_01–03_*.txt. Значение shared hit — обращения к страницам в общем кэше.\nЛогарифмическая шкала. В запросе 3 число обращений не изменилось.',
        [10,100,1000,10000],(9,12500),'Число обращений (логарифмическая шкала)',0)),
    ('graph_03_insert_time',write_chart(write_time,
        'Стоимость записи с дополнительными индексами',
        'Медианное время вставки партии из 10 000 строк  •  пять прогонов',
        'Источник: performance/explain_04_index_write_cost.txt. В activities добавлен один индекс,\nв registrations — два одновременно. Измеряется совместный эффект двух индексов.',
        'Время, мс',3,95)),
    ('graph_04_insert_wal',write_chart(write_wal,
        'Объём журнала WAL при вставке',
        'Медианы пяти прогонов  •  партия по 10 000 строк',
        'Источник: performance/explain_04_index_write_cost.txt. 1 МБ = 1 000 000 байт.\nДополнительные индексы увеличивают объём записываемого WAL.',
        'Объём WAL, МБ',3,6)),
]
for name, fig in figures:
    fig.savefig(out / f'{name}.png', dpi=180)
    plt.close(fig)

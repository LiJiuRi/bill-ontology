const { createApp, ref, nextTick } = Vue;

createApp({
  setup() {
    const tab = ref('graph');

    /* ---------- 本体图谱 ---------- */
    const selected = ref(null);
    const metrics = ref([]);
    const initGraph = async () => {
      const [graph, m] = await Promise.all([
        fetch('/api/ontology/graph').then(r => r.json()),
        fetch('/api/ontology/metrics').then(r => r.json()),
      ]);
      metrics.value = m;
      await nextTick();
      const nodes = graph.nodes.map(n => ({ data: { id: n.id, label: n.label, comment: n.comment, table: n.table, columns: n.columns } }));
      const edges = graph.edges.map(e => ({ data: { source: e.source, target: e.target, label: e.label } }));
      cytoscape({
        container: document.getElementById('cy'),
        elements: [...nodes, ...edges],
        style: [
          { selector: 'node', style: { 'label': 'data(label)', 'background-color': '#409eff', 'color': '#303133', 'font-size': 12, 'width': 46, 'height': 46, 'text-valign': 'bottom', 'text-margin-y': 6 } },
          { selector: 'edge', style: { 'label': 'data(label)', 'width': 2, 'line-color': '#c0c4cc', 'target-arrow-color': '#c0c4cc', 'target-arrow-shape': 'triangle', 'curve-style': 'bezier', 'font-size': 9, 'color': '#909399', 'text-background-color': '#fff', 'text-background-opacity': 1 } },
          { selector: 'node:selected', style: { 'background-color': '#e6a23c' } },
        ],
        layout: { name: 'cose', animate: true, nodeOverlap: 20, idealEdgeLength: 90 },
      }).on('tap', 'node', evt => { selected.value = evt.target.data(); });
    };

    /* ---------- 对话查询 ---------- */
    const messages = ref([]);
    const input = ref('');
    const busy = ref(false);
    const chatBox = ref(null);
    const send = async () => {
      const q = input.value.trim();
      if (!q || busy.value) return;
      input.value = '';
      messages.value.push({ role: 'user', text: q, t: Date.now() });
      busy.value = true;
      try {
        const r = await fetch('/api/ask', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ question: q }),
        });
        const data = await r.json();
        messages.value.push({ role: 'agent', text: data.answer || ('请求失败: HTTP ' + r.status), t: Date.now() });
      } catch (e) {
        messages.value.push({ role: 'agent', text: '请求异常: ' + e.message, t: Date.now() });
      } finally {
        busy.value = false;
        await nextTick();
        if (chatBox.value) chatBox.value.scrollTop = chatBox.value.scrollHeight;
      }
    };

    /* ---------- 评测看板 ---------- */
    const questions = ref([]);
    const report = ref(null);
    const running = ref(false);
    const loadQuestions = async () => {
      try { questions.value = await fetch('/api/eval/questions').then(r => r.json()); }
      catch (e) { questions.value = []; }
    };
    const runEval = async () => {
      if (running.value) return;
      running.value = true;
      try { report.value = await fetch('/api/eval/run', { method: 'POST' }).then(r => r.json()); }
      catch (e) { ElementPlus.ElMessage.error('评测失败: ' + e.message); }
      finally { running.value = false; }
    };

    initGraph();
    loadQuestions();

    return { tab, selected, metrics, messages, input, busy, chatBox, send, questions, report, running, runEval };
  },
}).use(ElementPlus).mount('#app');

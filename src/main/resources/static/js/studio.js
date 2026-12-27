const { createApp } = Vue;

createApp({
    data() {
        return {
            workspaces: [],
            activeWs: null,
            documents: [],
            newWsName: '',
            tab: 'chat',
            tabs: [
                { id: 'chat', label: 'RAG Chatbot' },
                { id: 'feynman', label: 'Feynman Tutor' },
                { id: 'heatgraph', label: 'Mastery Heat-Graph' },
                { id: 'synthesis', label: 'Cross-Doc Synthesis' },
                { id: 'flashcards', label: 'SM-2 Flashcards' },
                { id: 'podcast', label: 'Micro-Podcast' }
            ],
            loading: false,
            errorMsg: '',
            question: '',
            chatMessages: [],
            feynmanConcept: '',
            feynmanExplanation: '',
            feynmanMessages: [],
            heatNodes: [],
            synthesisResult: '',
            dueCards: [],
            podcastTopic: '',
            podcastScript: '',
            speaking: false,
            pollTimer: null
        };
    },
    mounted() {
        this.loadWorkspaces();
    },
    methods: {
        renderMd(text) {
            if (!text) return '';
            return window.marked ? window.marked.parse(text) : text;
        },
        scrollToBottom(refName) {
            this.$nextTick(() => {
                const el = this.$refs[refName];
                if (el) el.scrollTop = el.scrollHeight;
            });
        },
        async api(url, options = {}) {
            this.errorMsg = '';
            const res = await fetch(url, { credentials: 'include', ...options });
            const json = await res.json();
            if (!res.ok || !json.success) {
                throw new Error(json.message || 'Request failed');
            }
            return json.data;
        },
        async loadWorkspaces() {
            try {
                this.workspaces = await this.api('/api/workspaces');
                if (this.workspaces.length && !this.activeWs) {
                    this.selectWorkspace(this.workspaces[0]);
                }
            } catch (e) { this.errorMsg = e.message; }
        },
        async createWorkspace() {
            if (!this.newWsName.trim()) return;
            try {
                const ws = await this.api('/api/workspaces', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ name: this.newWsName.trim(), description: '' })
                });
                this.newWsName = '';
                this.workspaces.unshift(ws);
                this.selectWorkspace(ws);
            } catch (e) { this.errorMsg = e.message; }
        },
        async selectWorkspace(ws) {
            this.activeWs = ws;
            this.loadDocuments();
            this.loadChatHistory();
        },
        async loadDocuments() {
            if (!this.activeWs) return;
            try {
                this.documents = await this.api(`/api/workspaces/${this.activeWs.id}/documents`);
                const pending = this.documents.some(d => d.status === 'PENDING' || d.status === 'PROCESSING');
                clearTimeout(this.pollTimer);
                if (pending) {
                    this.pollTimer = setTimeout(() => this.loadDocuments(), 3000);
                }
            } catch (e) { this.errorMsg = e.message; }
        },
        async uploadPdf(ev) {
            const file = ev.target.files[0];
            if (!file || !this.activeWs) return;
            const form = new FormData();
            form.append('file', file);
            try {
                await this.api(`/api/workspaces/${this.activeWs.id}/documents`, { method: 'POST', body: form });
                ev.target.value = '';
                this.loadDocuments();
            } catch (e) { this.errorMsg = e.message; }
        },
        async deleteDoc(docId) {
            try {
                await this.api(`/api/workspaces/documents/${docId}`, { method: 'DELETE' });
                this.loadDocuments();
            } catch (e) { this.errorMsg = e.message; }
        },
        async loadChatHistory() {
            if (!this.activeWs) return;
            try {
                const msgs = await this.api(`/api/workspaces/${this.activeWs.id}/chat/history`);
                this.chatMessages = (msgs || []).map(m => ({ role: m.role, content: m.content, citations: [] }));
                this.scrollToBottom('chatBox');
            } catch (e) { /* ignore initial empty */ }
        },
        async clearChat() {
            if (!this.activeWs) return;
            try {
                await this.api(`/api/workspaces/${this.activeWs.id}/chat/history`, { method: 'DELETE' });
                this.chatMessages = [];
            } catch (e) { this.errorMsg = e.message; }
        },
        switchTab(id) {
            this.tab = id;
            if (id === 'heatgraph') this.loadHeatGraph();
            if (id === 'flashcards') this.loadFlashcards();
        },
        async askStream() {
            if (!this.question.trim() || !this.activeWs || this.loading) return;
            const q = this.question.trim();
            this.question = '';
            this.loading = true;
            this.errorMsg = '';

            this.chatMessages.push({ role: 'user', content: q });
            const assistantMsg = { role: 'assistant', content: '', citations: [] };
            this.chatMessages.push(assistantMsg);
            this.scrollToBottom('chatBox');

            try {
                const res = await fetch(`/api/workspaces/${this.activeWs.id}/ask/stream`, {
                    method: 'POST',
                    credentials: 'include',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ question: q })
                });
                if (!res.ok) {
                    const errJson = await res.json().catch(() => ({}));
                    throw new Error(errJson.message || `Stream failed (${res.status})`);
                }
                const reader = res.body.getReader();
                const decoder = new TextDecoder();
                let buffer = '';
                while (true) {
                    const { value, done } = await reader.read();
                    if (done) break;
                    buffer += decoder.decode(value, { stream: true });
                    const events = buffer.split('\n\n');
                    buffer = events.pop();
                    for (const block of events) {
                        const eventLine = block.match(/^event:(.*)$/m)?.[1]?.trim();
                        const dataLine = block.match(/^data:(.*)$/m)?.[1]?.trim();
                        if (!dataLine) continue;
                        if (eventLine === 'citations') assistantMsg.citations = JSON.parse(dataLine);
                        if (eventLine === 'token') {
                            assistantMsg.content += JSON.parse(dataLine).text;
                            this.scrollToBottom('chatBox');
                        }
                    }
                }
            } catch (e) {
                assistantMsg.content = 'Error: ' + e.message;
                this.errorMsg = e.message;
            } finally {
                this.loading = false;
                this.scrollToBottom('chatBox');
            }
        },
        async runFeynman() {
            if (!this.feynmanConcept.trim() || !this.feynmanExplanation.trim() || this.loading) return;
            const exp = this.feynmanExplanation.trim();
            this.feynmanExplanation = '';
            this.loading = true;
            this.feynmanMessages.push({ role: 'user', content: exp });
            this.scrollToBottom('feynmanBox');
            try {
                const res = await this.api(`/api/study/workspaces/${this.activeWs.id}/feynman`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ concept: this.feynmanConcept, explanation: exp })
                });
                this.feynmanMessages.push({
                    role: 'assistant',
                    score: res.accuracyScore,
                    feedback: res.feedback,
                    followUp: res.socraticFollowUp
                });
                this.scrollToBottom('feynmanBox');
            } catch (e) { this.errorMsg = e.message; }
            finally { this.loading = false; }
        },
        async loadHeatGraph() {
            try {
                const data = await this.api(`/api/study/workspaces/${this.activeWs.id}/heat-graph`);
                this.heatNodes = data.nodes || [];
            } catch (e) { this.errorMsg = e.message; }
        },
        async runSynthesis() {
            this.loading = true;
            try {
                this.synthesisResult = await this.api(`/api/study/workspaces/${this.activeWs.id}/synthesize`, { method: 'POST' });
            } catch (e) { this.errorMsg = e.message; }
            finally { this.loading = false; }
        },
        async loadFlashcards() {
            try { this.dueCards = await this.api('/api/study/flashcards/due'); }
            catch (e) { this.errorMsg = e.message; }
        },
        async reviewCard(id, quality) {
            try {
                await this.api(`/api/study/flashcards/${id}/review`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ quality })
                });
                this.loadFlashcards();
            } catch (e) { this.errorMsg = e.message; }
        },
        async runPodcast() {
            this.loading = true;
            try {
                this.podcastScript = await this.api(`/api/study/workspaces/${this.activeWs.id}/podcast`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ topic: this.podcastTopic, language: 'Bangla + English' })
                });
            } catch (e) { this.errorMsg = e.message; }
            finally { this.loading = false; }
        },
        toggleSpeech() {
            if (!window.speechSynthesis) return;
            if (this.speaking) {
                window.speechSynthesis.cancel();
                this.speaking = false;
                return;
            }
            const utterance = new SpeechSynthesisUtterance(this.podcastScript.replace(/[#*_`]/g, ''));
            utterance.onend = () => { this.speaking = false; };
            this.speaking = true;
            window.speechSynthesis.speak(utterance);
        }
    }
}).mount('#app');

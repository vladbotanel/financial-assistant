<script setup>
import { ref, nextTick, onMounted } from 'vue'
import { aiApi } from '../api'
import { useSession } from '../composables/session'
import { toastError } from '../composables/ui'
import MonthPicker from '../components/MonthPicker.vue'
import { dateTime, simpleMarkdown } from '../utils'

const { session } = useSession()
const status = ref(null)
const now = new Date()
const year = ref(now.getFullYear())
const month = ref(now.getMonth() + 1)
const insights = ref(null)
const insightsLoading = ref(false)

const messages = ref([])
const input = ref('')
const sending = ref(false)
const usage = ref(null)
const chatBox = ref(null)
const suggestions = [
  'Cat am cheltuit luna asta?',
  'Pe ce cheltui cei mai multi bani?',
  'Ma incadrez in bugete?',
  'Cum pot economisi mai mult?',
  '/summary',
  '/usage',
]

async function loadStatus() {
  try {
    status.value = await aiApi.status()
  } catch (e) {
    status.value = { available: false }
  }
}

async function generateInsights() {
  insightsLoading.value = true
  try {
    insights.value = await aiApi.insights(session.userId, year.value, month.value)
  } catch (e) {
    toastError(e)
  } finally {
    insightsLoading.value = false
  }
}

async function scrollDown() {
  await nextTick()
  if (chatBox.value) chatBox.value.scrollTop = chatBox.value.scrollHeight
}

async function send(text = input.value) {
  const message = text.trim()
  if (!message || sending.value) return
  const history = messages.value.filter((m) => !m.error).map(({ role, content }) => ({ role, content }))
  messages.value.push({ role: 'user', content: message })
  input.value = ''
  sending.value = true
  scrollDown()
  try {
    const res = await aiApi.chat({ userId: session.userId, message, history })
    messages.value.push({ role: 'assistant', content: res.reply })
    usage.value = res
  } catch (e) {
    messages.value.push({ role: 'assistant', content: 'Nu am putut raspunde: ' + (e.response?.data?.message || e.message), error: true })
  } finally {
    sending.value = false
    scrollDown()
  }
}

function resetChat() {
  messages.value = []
  usage.value = null
}

onMounted(loadStatus)
</script>

<template>
  <div class="d-flex align-center mb-4">
    <h2 class="page-title">Asistent AI</h2>
    <v-chip v-if="status" class="ml-4" size="small" :color="status.available ? 'success' : 'error'" variant="tonal"
            :prepend-icon="status.available ? 'mdi-robot' : 'mdi-robot-off'">
      {{ status.available ? `Ollama · ${status.model}` : 'Ollama nu ruleaza' }}
    </v-chip>
  </div>

  <v-alert v-if="status && !status.available" type="warning" variant="tonal" class="mb-4">
    Modelul local nu raspunde. Porneste Ollama (<code>ollama serve</code>) si verifica ca ai modelul
    (<code>ollama pull gemma3:1b</code>).
  </v-alert>

  <v-row>
    <v-col cols="12" lg="5">
      <v-card title="Analiza lunii" prepend-icon="mdi-lightbulb-on">
        <v-card-text>
          <div class="d-flex align-center flex-wrap ga-2 mb-3">
            <MonthPicker v-model:year="year" v-model:month="month" />
            <v-spacer />
            <v-btn color="secondary" :loading="insightsLoading" prepend-icon="mdi-auto-fix" @click="generateInsights">Genereaza</v-btn>
          </div>
          <p class="text-body-2 text-medium-emphasis mb-3">
            Serverul calculeaza totalurile si comparatiile cu luna trecuta, iar modelul AI le transforma
            in observatii si sfaturi.
          </p>
          <v-skeleton-loader v-if="insightsLoading" type="paragraph, paragraph" />
          <div v-else-if="insights">
            <div class="ai-text text-body-1" v-html="simpleMarkdown(insights.text)" />
            <div class="text-caption text-medium-emphasis mt-3">Generat de {{ insights.model }} la {{ dateTime(insights.generatedAt) }}</div>
          </div>
        </v-card-text>
      </v-card>
    </v-col>

    <v-col cols="12" lg="7">
      <v-card title="Intreaba despre finantele tale" prepend-icon="mdi-chat">
        <template #append>
          <v-btn variant="text" size="small" prepend-icon="mdi-refresh" @click="resetChat">Conversatie noua</v-btn>
        </template>
        <div ref="chatBox" class="chat-box pa-4 bg-grey-lighten-4">
          <div v-if="!messages.length" class="text-medium-emphasis text-center mt-10">
            Asistentul vede conturile, bugetele, obiectivele si cheltuielile tale din ultimele luni.<br />
            Comenzi speciale: <code>/summary</code> rezuma conversatia, <code>/usage</code> arata cat context s-a folosit.
          </div>
          <div v-for="(m, i) in messages" :key="i" class="d-flex mb-3" :class="m.role === 'user' ? 'justify-end' : ''">
            <v-avatar v-if="m.role !== 'user'" size="32" color="secondary" class="mr-2"><v-icon size="18">mdi-robot</v-icon></v-avatar>
            <div class="chat-bubble pa-3 rounded-lg text-body-2"
                 :class="m.role === 'user' ? 'bg-primary' : m.error ? 'bg-red-lighten-5' : 'bg-white elevation-1'"
                 v-html="simpleMarkdown(m.content)" />
          </div>
          <div v-if="sending" class="d-flex align-center text-medium-emphasis">
            <v-progress-circular indeterminate size="18" width="2" class="mr-2" /> Asistentul scrie...
          </div>
        </div>
        <v-card-text>
          <div class="d-flex flex-wrap ga-2 mb-3">
            <v-chip v-for="s in suggestions" :key="s" size="small" variant="outlined" :disabled="sending" @click="send(s)">{{ s }}</v-chip>
          </div>
          <v-text-field v-model="input" placeholder="Scrie o intrebare..." hide-details :disabled="sending"
                        append-inner-icon="mdi-send" @click:append-inner="send()" @keyup.enter="send()" />
          <div v-if="usage" class="mt-3">
            <div class="d-flex justify-space-between text-caption text-medium-emphasis">
              <span>Context folosit</span><span>{{ usage.contextUsed }} / {{ usage.contextSize }} tokeni</span>
            </div>
            <v-progress-linear :model-value="(usage.contextUsed / usage.contextSize) * 100" height="6" rounded
                               :color="usage.contextUsed / usage.contextSize > 0.8 ? 'warning' : 'primary'" />
          </div>
        </v-card-text>
      </v-card>
    </v-col>
  </v-row>
</template>

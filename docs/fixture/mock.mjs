// Local test only. Uses the production request validator, without calling an external model.
import { makeServer } from '../../server/server.mjs'
const token = process.env.SMARTUSE_TOKEN
makeServer(token, async input => {
  const item = input.elements.find(e => e.label.toLowerCase() === 'coffee')
  if (!item || input.goal !== 'coffee') {
    return { action: 'ask', id: null, text: '', message: 'Type coffee on the test board.' }
  }
  return { action: 'tap', id: item.id, text: '', message: 'Tap Coffee' }
}).listen(8787, '127.0.0.1', () => console.log('Test planner ready on loopback port 8787'))

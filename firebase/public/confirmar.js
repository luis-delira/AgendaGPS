// Página pública para confirmar, reagendar o cancelar una cita. Usa un solo documento de Firestore,
// confirmations/{token}, con el token que viene en el enlace después de "#".
(() => {
  const DOCUMENTOS = 'projects/agendagps-8dd7f/databases/(default)/documents';
  const API = `https://firestore.googleapis.com/v1/${DOCUMENTOS}`;
  const $ = (id) => document.getElementById(id);
  let token = '';

  function mostrar(titulo, texto, { cita = false, confirmar = false, cambiar = false, reintentar = false } = {}) {
    $('titulo').textContent = titulo;
    $('texto').textContent = texto;
    $('cita').hidden = !cita;
    $('confirmar').hidden = !confirmar;
    $('reagendar').hidden = $('cancelar').hidden = !cambiar;
    $('reintentar').hidden = !reintentar;
    $('error').hidden = true;
  }

  const RESPUESTAS = {
    confirmed: () => mostrar('¡Cita confirmada! 💖', 'Gracias por avisarme. ¡Te espero!', { cita: true, cambiar: true }),
    reschedule: () => mostrar('Recibí tu solicitud 💖', 'Te escribo pronto para acordar otra fecha.', { cita: true }),
    cancelled: () => mostrar('Tu cita quedó cancelada', 'Gracias por avisarme. Escríbeme cuando quieras agendar otra.', { cita: true }),
  };

  async function cargar() {
    token = location.hash.slice(1);
    const noDisponible = () => mostrar('Este enlace ya no está disponible', 'Es posible que tu cita haya cambiado. Escríbeme para confirmarla.');
    if (!/^[A-Za-z0-9]{32}$/.test(token)) return noDisponible();
    mostrar('Cargando tu cita…', '');
    try {
      const respuesta = await fetch(`${API}/confirmations/${token}`);
      if (respuesta.status === 404 || respuesta.status === 403) return noDisponible();
      if (!respuesta.ok) throw new Error(`HTTP ${respuesta.status}`);
      const campos = (await respuesta.json()).fields || {};
      $('servicio').textContent = campos.serviceName?.stringValue || 'Cita';
      $('fecha').textContent = campos.dateText?.stringValue || '';

      const estado = campos.status?.stringValue;
      if (new Date(campos.date?.timestampValue) <= new Date() && estado !== 'cancelled') {
        return mostrar('Esta cita ya pasó', 'Escríbeme si quieres agendar otra.', { cita: true });
      }
      if (RESPUESTAS[estado]) return RESPUESTAS[estado]();
      const nombre = campos.firstName?.stringValue;
      mostrar(nombre ? `¡Hola, ${nombre}!` : '¡Hola!', '¿Me confirmas tu asistencia?', { cita: true, confirmar: true, cambiar: true });
    } catch (error) {
      console.error(error);
      mostrar('No se pudo cargar tu cita', 'Revisa tu conexión a internet e inténtalo de nuevo.', { reintentar: true });
    }
  }

  async function responder(boton, estado) {
    const botones = ['confirmar', 'reagendar', 'cancelar'].map($);
    const etiqueta = boton.textContent;
    botones.forEach((b) => { b.disabled = true; });
    boton.textContent = 'Un momento…';
    $('error').hidden = true;
    try {
      const respuesta = await fetch(`${API}:commit`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          writes: [{
            update: { name: `${DOCUMENTOS}/confirmations/${token}`, fields: { status: { stringValue: estado } } },
            updateMask: { fieldPaths: ['status'] },
            updateTransforms: [{ fieldPath: 'confirmedAt', setToServerValue: 'REQUEST_TIME' }],
            currentDocument: { exists: true },
          }],
        }),
      });
      // 403 o 404: ya se respondió en otra pestaña, o la cita cambió. Se vuelve a leer.
      if (respuesta.status === 403 || respuesta.status === 404) return cargar();
      if (!respuesta.ok) throw new Error(`HTTP ${respuesta.status}`);
      RESPUESTAS[estado]();
    } catch (error) {
      console.error(error);
      $('error').textContent = 'No se pudo guardar tu respuesta. Revisa tu conexión e inténtalo de nuevo.';
      $('error').hidden = false;
    } finally {
      botones.forEach((b) => { b.disabled = false; });
      boton.textContent = etiqueta;
    }
  }

  $('confirmar').addEventListener('click', (e) => responder(e.target, 'confirmed'));
  $('reagendar').addEventListener('click', (e) => responder(e.target, 'reschedule'));
  $('cancelar').addEventListener('click', (e) => {
    if (confirm('¿Segura que quieres cancelar tu cita?')) responder(e.target, 'cancelled');
  });
  $('reintentar').addEventListener('click', cargar);
  addEventListener('hashchange', cargar);
  cargar();
})();

// Página pública para confirmar una cita. Lee y confirma un solo documento de Firestore,
// confirmations/{token}, con el token que viene en el enlace después de "#".
(() => {
  const DOCUMENTOS = 'projects/agendagps-8dd7f/databases/(default)/documents';
  const API = `https://firestore.googleapis.com/v1/${DOCUMENTOS}`;
  const $ = (id) => document.getElementById(id);
  let token = '';

  function mostrar(titulo, texto, { cita = false, confirmar = false, reintentar = false } = {}) {
    $('titulo').textContent = titulo;
    $('texto').textContent = texto;
    $('cita').hidden = !cita;
    $('confirmar').hidden = !confirmar;
    $('reintentar').hidden = !reintentar;
    $('error').hidden = true;
  }

  const confirmada = () => mostrar('¡Cita confirmada! 💖', 'Gracias por avisarme. ¡Te espero!', { cita: true });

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

      if (campos.status?.stringValue === 'confirmed') return confirmada();
      if (new Date(campos.date?.timestampValue) <= new Date()) {
        return mostrar('Esta cita ya pasó', 'Escríbeme si quieres agendar otra.', { cita: true });
      }
      const nombre = campos.firstName?.stringValue;
      mostrar(nombre ? `¡Hola, ${nombre}!` : '¡Hola!', '¿Me confirmas tu asistencia?', { cita: true, confirmar: true });
    } catch (error) {
      console.error(error);
      mostrar('No se pudo cargar tu cita', 'Revisa tu conexión a internet e inténtalo de nuevo.', { reintentar: true });
    }
  }

  async function confirmar() {
    const boton = $('confirmar');
    boton.disabled = true;
    boton.textContent = 'Confirmando…';
    $('error').hidden = true;
    try {
      const respuesta = await fetch(`${API}:commit`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          writes: [{
            update: { name: `${DOCUMENTOS}/confirmations/${token}`, fields: { status: { stringValue: 'confirmed' } } },
            updateMask: { fieldPaths: ['status'] },
            updateTransforms: [{ fieldPath: 'confirmedAt', setToServerValue: 'REQUEST_TIME' }],
            currentDocument: { exists: true },
          }],
        }),
      });
      // 403 o 404: ya se confirmó en otra pestaña, o la cita cambió. Se vuelve a leer.
      if (respuesta.status === 403 || respuesta.status === 404) return cargar();
      if (!respuesta.ok) throw new Error(`HTTP ${respuesta.status}`);
      confirmada();
    } catch (error) {
      console.error(error);
      $('error').textContent = 'No se pudo confirmar tu cita. Revisa tu conexión e inténtalo de nuevo.';
      $('error').hidden = false;
    } finally {
      boton.disabled = false;
      boton.textContent = 'Confirmar cita';
    }
  }

  $('confirmar').addEventListener('click', confirmar);
  $('reintentar').addEventListener('click', cargar);
  addEventListener('hashchange', cargar);
  cargar();
})();

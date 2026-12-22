// Página pública de la encuesta. Lee y responde un solo documento de Firestore,
// surveys/{token}, con el token que viene en el enlace después de "#".
(() => {
  const PROYECTO = 'agendagps-8dd7f';
  const DOCUMENTOS = `projects/${PROYECTO}/databases/(default)/documents`;
  const API = `https://firestore.googleapis.com/v1/${DOCUMENTOS}`;
  const OBLIGATORIAS = ['atencion', 'servicio', 'cita'];
  const TEXTOS = ['gusto', 'mejorar'];

  const $ = (id) => document.getElementById(id);
  const formulario = $('encuesta');
  let token = '';

  function avisar(titulo, texto = '', reintentar = false) {
    formulario.hidden = true;
    $('aviso').hidden = false;
    $('aviso-titulo').textContent = titulo;
    $('aviso-texto').textContent = texto;
    $('reintentar').hidden = !reintentar;
  }

  const yaRespondida = () => avisar('¡Gracias! 💖', 'Ya recibimos tus respuestas de esta encuesta.');
  const noDisponible = () => avisar('Esta encuesta no está disponible', 'Revisa que el enlace esté completo o pide que te lo envíen de nuevo.');

  async function cargar() {
    token = location.hash.slice(1);
    if (!/^[A-Za-z0-9]{32}$/.test(token)) return noDisponible();
    avisar('Cargando tu encuesta…');
    try {
      const respuesta = await fetch(`${API}/surveys/${token}`);
      if (respuesta.status === 404 || respuesta.status === 403) return noDisponible();
      if (!respuesta.ok) throw new Error(`HTTP ${respuesta.status}`);
      const campos = (await respuesta.json()).fields || {};
      if (campos.status?.stringValue === 'answered') return yaRespondida();

      const nombre = campos.firstName?.stringValue;
      const servicio = campos.serviceName?.stringValue;
      $('saludo').textContent = nombre ? `¡Hola, ${nombre}!` : '¡Hola!';
      $('intro').textContent = servicio
        ? `Cuéntanos cómo te fue con tu servicio: ${servicio}.`
        : 'Cuéntanos cómo te fue en tu visita.';
      $('aviso').hidden = true;
      formulario.hidden = false;
    } catch (error) {
      console.error(error);
      avisar('No pudimos cargar tu encuesta', 'Revisa tu conexión a internet e inténtalo de nuevo.', true);
    }
  }

  function mostrarError(texto) {
    $('error').textContent = texto;
    $('error').hidden = !texto;
  }

  async function enviar(evento) {
    evento.preventDefault();
    const datos = new FormData(formulario);
    if (OBLIGATORIAS.some((p) => !datos.get(p))) {
      return mostrarError('Te falta responder alguna pregunta.');
    }
    mostrarError('');

    const respuestas = {
      atencion: { integerValue: datos.get('atencion') },
      servicio: { stringValue: datos.get('servicio') },
      cita: { stringValue: datos.get('cita') },
    };
    for (const campo of TEXTOS) {
      const texto = $(campo).value.trim();
      if (texto) respuestas[campo] = { stringValue: texto };
    }

    const boton = $('enviar');
    boton.disabled = true;
    boton.textContent = 'Enviando…';
    try {
      const respuesta = await fetch(`${API}:commit`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          writes: [{
            update: {
              name: `${DOCUMENTOS}/surveys/${token}`,
              fields: { status: { stringValue: 'answered' }, answers: { mapValue: { fields: respuestas } } },
            },
            updateMask: { fieldPaths: ['status', 'answers'] },
            updateTransforms: [{ fieldPath: 'answeredAt', setToServerValue: 'REQUEST_TIME' }],
            currentDocument: { exists: true },
          }],
        }),
      });
      // 403: las reglas ya no la aceptan, casi siempre porque se respondió en otra pestaña
      if (respuesta.status === 403) return cargar();
      if (!respuesta.ok) throw new Error(`HTTP ${respuesta.status}`);
      avisar('¡Gracias por tu opinión! 💖', 'Tus respuestas nos ayudan a mejorar. ¡Te esperamos pronto!');
    } catch (error) {
      console.error(error);
      mostrarError('No pudimos enviar tus respuestas. Revisa tu conexión e inténtalo de nuevo.');
    } finally {
      boton.disabled = false;
      boton.textContent = 'Enviar respuestas';
    }
  }

  formulario.addEventListener('submit', enviar);
  $('reintentar').addEventListener('click', cargar);
  addEventListener('hashchange', cargar);
  cargar();
})();

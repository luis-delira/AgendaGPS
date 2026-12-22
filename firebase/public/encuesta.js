// Página pública de la encuesta. Lee y responde un solo documento de Firestore,
// surveys/{token}, con el token que viene en el enlace después de "#".
(() => {
  const PROYECTO = 'agendagps-8dd7f';
  const DOCUMENTOS = `projects/${PROYECTO}/databases/(default)/documents`;
  const API = `https://firestore.googleapis.com/v1/${DOCUMENTOS}`;
  const PREGUNTAS = ['general', 'atencion', 'resultado'];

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

  function crearEstrellas() {
    for (const grupo of document.querySelectorAll('[data-estrellas]')) {
      const fila = document.createElement('div');
      fila.className = 'estrellas';
      for (let n = 1; n <= 5; n++) {
        const etiqueta = document.createElement('label');
        const opcion = document.createElement('input');
        opcion.type = 'radio';
        opcion.name = grupo.dataset.estrellas;
        opcion.value = n;
        opcion.setAttribute('aria-label', n === 1 ? '1 estrella' : `${n} estrellas`);
        const estrella = document.createElement('span');
        estrella.textContent = '★';
        estrella.setAttribute('aria-hidden', 'true');
        etiqueta.append(opcion, estrella);
        fila.append(etiqueta);
      }
      fila.addEventListener('change', (e) => {
        [...fila.children].forEach((el, i) => el.classList.toggle('llena', i < Number(e.target.value)));
      });
      grupo.append(fila);
    }
  }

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
    if ([...PREGUNTAS, 'recomienda'].some((p) => !datos.get(p))) {
      return mostrarError('Te falta responder alguna pregunta.');
    }
    mostrarError('');

    const respuestas = { recomienda: { booleanValue: datos.get('recomienda') === 'si' } };
    for (const p of PREGUNTAS) respuestas[p] = { integerValue: datos.get(p) };
    const comentario = $('comentario').value.trim();
    if (comentario) respuestas.comentario = { stringValue: comentario };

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

  crearEstrellas();
  formulario.addEventListener('submit', enviar);
  $('reintentar').addEventListener('click', cargar);
  addEventListener('hashchange', cargar);
  cargar();
})();

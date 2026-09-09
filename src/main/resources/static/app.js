(function(){
  "use strict";

  var state = {
    loading: true,
    chip: 'all',
    query: '',
    selectedId: null,
    clients: [],
    accounts: [],
    movements: []
  };

  var nf = new Intl.NumberFormat('es-CO',{minimumFractionDigits:2, maximumFractionDigits:2});
  function money(n){ return '$ ' + nf.format(Math.abs(n)); }
  function signed(n){ return (n < 0 ? '− ' : '+ ') + money(n); }
  function $(id){ return document.getElementById(id); }
  function el(tag, cls, text){ var e = document.createElement(tag); if(cls) e.className = cls; if(text != null) e.textContent = text; return e; }

  function fmtDate(iso){
    var m = String(iso || '').match(/^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})/);
    return m ? (m[3]+'/'+m[2]+'/'+m[1]+' '+m[4]+':'+m[5]) : '—';
  }
  function fmtDay(iso){
    var m = String(iso || '').match(/^(\d{4})-(\d{2})-(\d{2})/);
    return m ? (m[3]+'/'+m[2]+'/'+m[1]) : '—';
  }

  function accountById(id){ for(var i=0;i<state.accounts.length;i++) if(state.accounts[i].id===id) return state.accounts[i]; return null; }
  function selected(){ return accountById(state.selectedId); }

  var PILL = { Ingreso:['in','+'], Retiro:['out','−'], Transferencia:['tr','→'] };

  var ESTADO = {
    ACTIVE:   { texto:'Activa',    badge:'badge ok',   tag:'' },
    INACTIVE: { texto:'Inactiva',  badge:'badge warn', tag:'tag warn' },
    DELETED:  { texto:'Eliminada', badge:'badge gone', tag:'tag gone' }
  };
  function estado(a){ return ESTADO[a && a.status] || ESTADO.ACTIVE; }

  function request(method, url, body){
    var opts = { method: method, headers: {} };
    if(body !== undefined){
      opts.headers['Content-Type'] = 'application/json';
      opts.body = JSON.stringify(body);
    }
    return fetch(url, opts).then(function(res){
      if(res.status === 204) return null;
      return res.json().catch(function(){ return null; }).then(function(payload){
        if(!res.ok) throw new Error(describeError(payload, res.status));
        return payload;
      });
    });
  }

  function describeError(payload, status){
    if(!payload) return 'El servidor respondió con un error ' + status + '.';
    if(payload.fieldErrors){
      return Object.keys(payload.fieldErrors).map(function(k){ return payload.fieldErrors[k]; }).join('. ');
    }
    return payload.message || ('El servidor respondió con un error ' + status + '.');
  }

  function mapClient(c){ return { id:c.id, name:c.fullName, email:c.email }; }

  function mapAccount(a){
    return {
      id: a.id,
      number: a.accountNumber,
      clientId: a.customerId,
      clientName: a.customerName,
      balance: Number(a.balance),
      status: a.status,
      createdAt: a.createdAt
    };
  }

  function mapMovement(t, accountId){
    var amount = Number(t.amount), label, value;
    if(t.type === 'DEPOSIT'){
      label = 'Ingreso';        value =  amount;
    } else if(t.type === 'WITHDRAWAL'){
      label = 'Retiro';         value = -amount;
    } else {
      label = 'Transferencia';  value = (t.accountId === accountId) ? -amount : amount;
    }
    var concept = t.description;
    if(!concept){
      if(t.type === 'TRANSFER'){
        concept = (t.accountId === accountId)
          ? 'Traslado a la cuenta ' + numberOf(t.targetAccountId)
          : 'Recibido de la cuenta ' + numberOf(t.accountId);
      } else {
        concept = 'Sin concepto';
      }
    }
    return { id:t.id, type:label, concept:concept, amount:value, date:fmtDate(t.createdAt) };
  }

  function numberOf(id){ var a = accountById(id); return a ? a.number : ('#' + id); }

  function connection(ok){
    $('connDot').style.background = ok ? 'var(--success)' : 'var(--danger)';
    $('connText').textContent = ok ? 'Conectado' : 'Sin conexión';
  }

  function loadAll(){
    return Promise.all([ request('GET','/customers'), request('GET','/accounts') ])
      .then(function(res){
        state.clients  = res[0].map(mapClient);
        state.accounts = res[1].map(mapAccount);
        if(!accountById(state.selectedId)){
          var visible = state.accounts.filter(function(x){ return x.status !== 'DELETED'; });
          var elegible = visible.length ? visible : state.accounts;
          state.selectedId = elegible.length ? elegible[0].id : null;
        }
        return loadMovements();
      })
      .then(function(){
        state.loading = false;
        connection(true);
        renderAll();
      })
      .catch(function(err){
        state.loading = false;
        connection(false);
        renderAll();
        toast('error', 'No se pudo cargar', err.message);
      });
  }

  function loadMovements(){
    var id = state.selectedId;
    if(id === null){ state.movements = []; return Promise.resolve(); }
    return request('GET', '/accounts/' + id + '/transactions').then(function(list){
      state.movements = list.map(function(t){ return mapMovement(t, id); });
    });
  }

  function reload(){ return loadAll(); }

  function toast(kind, title, message){
    var box = el('div', 'toast' + (kind === 'error' ? ' error' : ''));
    box.setAttribute('role', kind === 'error' ? 'alert' : 'status');
    var txt = el('div'); txt.style.display='grid'; txt.style.gap='2px'; txt.style.minWidth='0';
    txt.appendChild(el('span','t',title));
    txt.appendChild(el('span','m',message));
    var x = el('button','x','×');
    x.type='button'; x.setAttribute('aria-label','Cerrar');
    var kill = function(){ if(box.parentNode) box.parentNode.removeChild(box); };
    x.addEventListener('click', kill);
    box.appendChild(txt); box.appendChild(x);
    $('toasts').appendChild(box);
    setTimeout(kill, 5000);
  }

  function busy(btn, label, task){
    if(btn.disabled) return;
    var original = btn.textContent;
    btn.disabled = true; btn.classList.add('loading');
    btn.textContent = '';
    btn.appendChild(el('span','spin'));
    btn.appendChild(document.createTextNode(label));
    var restore = function(){
      btn.disabled = false;
      btn.classList.remove('loading');
      btn.textContent = original;
    };
    task().then(restore, function(err){
      restore();
      toast('error', 'No se pudo completar', err.message);
    });
  }

  function renderAccounts(){
    var list = $('accList');
    list.textContent = '';
    if(state.loading){
      for(var s=0;s<4;s++){
        var sk = el('div'); sk.style.padding='12px';
        var b1 = el('div','sk'); b1.style.width='70%'; sk.appendChild(b1);
        var b2 = el('div','sk'); b2.style.width='45%'; b2.style.marginTop='6px'; sk.appendChild(b2);
        list.appendChild(sk);
      }
      $('accCount').textContent = '…';
      return;
    }
    if(!state.accounts.length){
      $('accCount').textContent = '0';
      list.appendChild(el('p','empty','Todavía no hay cuentas. Crea un cliente y después su primera cuenta.'));
      return;
    }
    var rows = state.accounts.filter(function(a){

      if(state.chip === 'all'      && a.status === 'DELETED')  return false;
      if(state.chip === 'active'   && a.status !== 'ACTIVE')   return false;
      if(state.chip === 'inactive' && a.status !== 'INACTIVE') return false;
      if(state.chip === 'deleted'  && a.status !== 'DELETED')  return false;
      if(!state.query) return true;
      var q = state.query.toLowerCase();
      return a.number.toLowerCase().indexOf(q) >= 0 || (a.clientName || '').toLowerCase().indexOf(q) >= 0;
    });
    $('accCount').textContent = rows.length + ' / ' + state.accounts.length;
    if(!rows.length){
      var vacio = state.chip === 'deleted'  ? 'No hay cuentas eliminadas.'
                : state.chip === 'inactive' ? 'No hay cuentas inactivas.'
                : 'Ninguna cuenta coincide con el filtro.';
      list.appendChild(el('p','empty', vacio));
      return;
    }
    rows.forEach(function(a){
      var e = estado(a);
      var b = el('button','acct' + (a.status === 'ACTIVE' ? '' : ' muted')); b.type='button';
      if(a.id === state.selectedId) b.setAttribute('aria-current','true');
      var l1 = el('div','l1');
      var izq = el('span'); izq.style.minWidth = '0';
      izq.appendChild(el('span','num', a.number));
      if(e.tag) izq.appendChild(el('span', e.tag, e.texto));
      l1.appendChild(izq);
      l1.appendChild(el('span','bal', money(a.balance)));
      b.appendChild(l1);
      b.appendChild(el('span','holder', a.clientName || '—'));
      b.addEventListener('click', function(){
        if(a.id === state.selectedId) return;
        state.selectedId = a.id;
        renderAccounts();
        loadMovements().then(renderAll, function(err){
          toast('error','No se pudieron cargar los movimientos', err.message);
        });
      });
      list.appendChild(b);
    });
  }

  function renderHero(){
    var a = selected();
    $('selNum').textContent = a ? a.number : '—';
    $('selBal').textContent = money(a ? a.balance : 0);
    $('outMax').textContent = 'Máx. ' + money(a ? a.balance : 0);

    var badge = $('selState');
    badge.style.display = a ? '' : 'none';
    if(a){
      badge.textContent = estado(a).texto;
      badge.className = estado(a).badge;
    }
    renderAcciones(a);

    var movs = state.movements;
    $('selSub').textContent = a
      ? a.clientName + ' · abierta el ' + fmtDay(a.createdAt)
        + ' · última operación ' + (movs.length ? movs[0].date : 'ninguna')
      : (state.accounts.length ? 'Selecciona una cuenta en el panel izquierdo'
                               : 'Crea un cliente y su primera cuenta para empezar');

    var ingresos = 0, salidas = 0;
    movs.forEach(function(m){ if(m.amount > 0) ingresos += m.amount; else salidas += m.amount; });
    var neto = ingresos + salidas;

    var kpis = [
      ['Entradas', '+ ' + money(ingresos), 'var(--success)'],
      ['Salidas',  '− ' + money(salidas), 'var(--danger)'],
      ['Neto',     signed(neto), 'var(--text)']
    ];
    var box = $('kpis'); box.textContent = '';
    kpis.forEach(function(k){
      var d = el('div');
      d.appendChild(el('span','eyebrow',k[0]));
      var b = el('b', null, k[1]); b.style.color = k[2];
      d.appendChild(b);
      box.appendChild(d);
    });
  }

  function renderAcciones(a){
    var box = $('acciones');
    box.textContent = '';
    if(!a) return;

    function boton(texto, clase, destino, confirmar){
      var b = el('button', 'btn small ' + clase, texto);
      b.type = 'button';
      b.addEventListener('click', function(){
        if(confirmar && !window.confirm(confirmar)) return;
        busy(b, texto, function(){
          return request('PATCH', '/accounts/' + a.id + '/status', { status: destino })
            .then(function(){ return reload(); })
            .then(function(){
              toast('ok', 'Cuenta ' + a.number, 'Ahora está ' + ESTADO[destino].texto.toLowerCase() + '.');
            });
        });
      });
      box.appendChild(b);
    }

    if(a.status === 'ACTIVE'){
      boton('Inactivar', 'secondary', 'INACTIVE', null);
      boton('Eliminar', 'danger', 'DELETED',
            'La cuenta ' + a.number + ' saldrá del listado, pero sus movimientos quedan guardados '
            + 'y podrás recuperarla desde el filtro «Eliminadas».\n\n¿Eliminar la cuenta?');
    } else if(a.status === 'INACTIVE'){
      boton('Reactivar', 'primary', 'ACTIVE', null);
      boton('Eliminar', 'danger', 'DELETED',
            'La cuenta ' + a.number + ' saldrá del listado, pero sus movimientos quedan guardados '
            + 'y podrás recuperarla desde el filtro «Eliminadas».\n\n¿Eliminar la cuenta?');
    } else {
      boton('Recuperar', 'primary', 'ACTIVE', null);
    }
  }

  function renderMovements(){
    var movs = state.movements, list = $('movList');
    list.textContent = '';
    if(state.loading){
      for(var i=0;i<5;i++){
        var w = el('div'); w.style.padding='12px 16px';
        var s1 = el('div','sk'); s1.style.width='40%'; w.appendChild(s1);
        var s2 = el('div','sk'); s2.style.width='80%'; s2.style.marginTop='6px'; w.appendChild(s2);
        list.appendChild(w);
      }
      $('movCount').textContent = '…';
      $('subtotal').textContent = money(0);
      return;
    }
    $('movCount').textContent = movs.length + (movs.length === 1 ? ' registro' : ' registros');
    if(!movs.length){
      list.appendChild(el('p','empty', selected()
        ? 'Esta cuenta aún no tiene movimientos. Registra el primero con los formularios del centro.'
        : 'Selecciona una cuenta para ver sus movimientos.'));
      $('subtotal').textContent = money(0);
      return;
    }
    movs.forEach(function(m){
      var kind = PILL[m.type];
      var row = el('div','mov');
      var txt = el('div','txt');
      var pill = el('span','pill ' + kind[0]);
      pill.appendChild(el('span', null, kind[1]));
      pill.appendChild(document.createTextNode(m.type));
      txt.appendChild(pill);
      txt.appendChild(el('span','concept', m.concept));
      txt.appendChild(el('span','when', m.date));
      row.appendChild(txt);
      row.appendChild(el('span','amt ' + (m.amount > 0 ? 'pos' : 'neg'), signed(m.amount)));
      list.appendChild(row);
    });
    $('subtotal').textContent = signed(movs.reduce(function(t,m){ return t+m.amount; },0));
  }

  function renderSelects(){
    var a = selected();

    var dst = $('trDst'); dst.textContent = '';
    state.accounts.filter(function(x){
      return x.status === 'ACTIVE' && (!a || x.id !== a.id);
    }).forEach(function(x){
      var o = el('option', null, x.number + ' · ' + (x.clientName || '—'));
      o.value = x.id; dst.appendChild(o);
    });

    var cli = $('accCli'); cli.textContent = '';
    state.clients.forEach(function(c){
      var o = el('option', null, c.name); o.value = c.id; cli.appendChild(o);
    });

    var box = $('cliList'); box.textContent = '';
    if(!state.clients.length){
      box.appendChild(el('p','empty','Aún no hay clientes. Crea el primero con el formulario de arriba.'));
      return;
    }
    state.clients.forEach(function(c){
      var r = el('div');
      r.style.cssText = 'display:flex;justify-content:space-between;gap:12px;font-size:13px;border-bottom:1px solid var(--border);padding:4px 0';
      r.appendChild(el('span', null, c.name));
      var mail = el('span', null, c.email);
      mail.style.color = 'var(--text-muted)';
      mail.style.overflow = 'hidden'; mail.style.textOverflow = 'ellipsis'; mail.style.whiteSpace = 'nowrap';
      r.appendChild(mail);
      box.appendChild(r);
    });
  }

  function renderAll(){ renderAccounts(); renderHero(); renderMovements(); renderSelects(); }

  function amountOf(input){
    var v = parseFloat(String(input.value).replace(',','.'));
    return isNaN(v) ? 0 : v;
  }
  function flagInvalid(input, bad){ input.classList.toggle('invalid', !!bad); }

  function requireAccount(){
    var a = selected();
    if(!a){
      toast('error','Sin cuenta seleccionada','Elige una cuenta en el panel de la izquierda.');
      return false;
    }
    if(a.status !== 'ACTIVE'){
      toast('error','Cuenta ' + estado(a).texto.toLowerCase(),
            'La cuenta ' + a.number + ' no admite movimientos. Reactívala primero.');
      return false;
    }
    return true;
  }

  $('formIn').addEventListener('submit', function(ev){
    ev.preventDefault();
    if(!requireAccount()) return;
    var amt = amountOf($('inAmt'));
    flagInvalid($('inAmt'), amt <= 0);
    if(amt <= 0){ toast('error','Importe no válido','El importe debe ser mayor que cero.'); return; }

    var id = state.selectedId;
    busy(this.querySelector('button[type=submit]'), 'Ingresando', function(){
      return request('POST', '/accounts/' + id + '/deposits',
                     { amount: amt, description: $('inCon').value.trim() || null })
        .then(function(){
          $('inAmt').value = ''; $('inCon').value = '';
          return reload();
        })
        .then(function(){ toast('ok','Ingreso registrado', money(amt) + ' acreditados en la cuenta.'); });
    });
  });

  $('formOut').addEventListener('submit', function(ev){
    ev.preventDefault();
    if(!requireAccount()) return;
    var amt = amountOf($('outAmt'));
    flagInvalid($('outAmt'), amt <= 0);
    if(amt <= 0){ toast('error','Importe no válido','El importe debe ser mayor que cero.'); return; }

    var id = state.selectedId;
    busy(this.querySelector('button[type=submit]'), 'Retirando', function(){
      return request('POST', '/accounts/' + id + '/withdrawals',
                     { amount: amt, description: $('outCon').value.trim() || null })
        .then(function(){
          $('outAmt').value = ''; $('outCon').value = '';
          return reload();
        })
        .then(function(){ toast('ok','Retiro registrado', money(amt) + ' retirados de la cuenta.'); });
    });
  });

  $('formTr').addEventListener('submit', function(ev){
    ev.preventDefault();
    if(!requireAccount()) return;
    var amt = amountOf($('trAmt'));
    flagInvalid($('trAmt'), amt <= 0);
    if(amt <= 0){ toast('error','Importe no válido','El importe debe ser mayor que cero.'); return; }
    var target = parseInt($('trDst').value, 10);
    if(isNaN(target)){ toast('error','Sin cuenta destino','Elige a qué cuenta transferir.'); return; }

    var id = state.selectedId;
    busy(this.querySelector('button[type=submit]'), 'Transfiriendo', function(){
      return request('POST', '/accounts/' + id + '/transfers',
                     { targetAccountId: target, amount: amt, description: $('trCon').value.trim() || null })
        .then(function(){
          $('trAmt').value = ''; $('trCon').value = '';
          return reload();
        })
        .then(function(){ toast('ok','Transferencia realizada', money(amt) + ' enviados a la cuenta ' + numberOf(target) + '.'); });
    });
  });

  $('formCli').addEventListener('submit', function(ev){
    ev.preventDefault();
    var name = $('cliName').value.trim(), mail = $('cliMail').value.trim();
    flagInvalid($('cliName'), !name);
    flagInvalid($('cliMail'), !mail);
    if(!name || !mail){ toast('error','Faltan datos','El nombre y el email son obligatorios.'); return; }

    busy(this.querySelector('button[type=submit]'), 'Creando', function(){
      return request('POST', '/customers', { fullName: name, email: mail })
        .then(function(){
          $('cliName').value = ''; $('cliMail').value = '';
          return reload();
        })
        .then(function(){ toast('ok','Cliente creado', name + ' ya puede tener cuentas.'); });
    });
  });

  $('formAcc').addEventListener('submit', function(ev){
    ev.preventDefault();
    var num = $('accNum').value.trim();
    var bal = amountOf($('accBal'));
    var cliId = parseInt($('accCli').value, 10);
    flagInvalid($('accNum'), !num);
    flagInvalid($('accBal'), bal < 0);
    if(!num){ toast('error','Falta el número','Escribe el número de la cuenta.'); return; }
    if(isNaN(cliId)){ toast('error','Sin cliente','Crea primero un cliente al que asignar la cuenta.'); return; }

    busy(this.querySelector('button[type=submit]'), 'Creando', function(){
      return request('POST', '/accounts', { accountNumber: num, initialBalance: bal, customerId: cliId })
        .then(function(created){
          $('accNum').value = ''; $('accBal').value = '';
          state.selectedId = created.id;
          return reload();
        })
        .then(function(){ toast('ok','Cuenta creada','La cuenta ' + num + ' está abierta con ' + money(bal) + '.'); });
    });
  });

  Array.prototype.forEach.call(document.querySelectorAll('.chip'), function(chip){
    chip.addEventListener('click', function(){
      state.chip = chip.getAttribute('data-chip');
      Array.prototype.forEach.call(document.querySelectorAll('.chip'), function(c){
        c.setAttribute('aria-pressed', c === chip ? 'true' : 'false');
      });
      renderAccounts();
    });
  });

  function setQuery(value, mirror){
    state.query = value.trim();
    if(mirror) mirror.value = value;
    renderAccounts();
  }
  $('filterAcc').addEventListener('input', function(e){ setQuery(e.target.value, $('searchTop')); });
  $('searchTop').addEventListener('input',  function(e){ setQuery(e.target.value, $('filterAcc')); });

  $('openAcc').addEventListener('click', function(){ $('accNum').focus(); });
  $('openCli').addEventListener('click', function(){ $('cliName').focus(); });

  var THEME_KEY = 'bankconnect.theme';
  function applyTheme(t){
    document.documentElement.setAttribute('data-theme', t);
    $('themeLabel').textContent = t === 'dark' ? 'Oscuro' : 'Claro';
    try{ localStorage.setItem(THEME_KEY, t); }catch(e){}
  }
  var stored = null;
  try{ stored = localStorage.getItem(THEME_KEY); }catch(e){}
  applyTheme(stored === 'dark' ? 'dark' : 'light');
  $('theme').addEventListener('click', function(){
    applyTheme(document.documentElement.getAttribute('data-theme') === 'dark' ? 'light' : 'dark');
  });

  renderAll();
  loadAll();
})();

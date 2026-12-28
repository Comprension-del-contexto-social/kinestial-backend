-- modelo-datos.md. No hay claves foráneas entre los dos esquemas: con acceso solo a
-- "movimiento" no se puede saber de quién es una sesión (RNF-03).
create schema if not exists identidad;
create schema if not exists movimiento;

create table identidad.institucion (
    id uuid primary key,
    nombre text not null
);

create table identidad.cuenta (
    id uuid primary key,
    rut text not null unique,
    nombre text not null,
    hash_contrasena text,
    estado text not null check (estado in ('PENDIENTE', 'ACTIVA', 'BLOQUEADA')),
    intentos_fallidos integer not null default 0,
    version_acceso integer not null,
    creada_en timestamptz not null,
    check (estado <> 'ACTIVA' or hash_contrasena is not null)
);

create table identidad.vinculo_profesional (
    id uuid primary key,
    cuenta_id uuid not null references identidad.cuenta,
    institucion_id uuid not null references identidad.institucion,
    especialidad text not null,
    activo boolean not null,
    creado_en timestamptz not null,
    revocado_en timestamptz
);
-- En el prototipo, cada especialista tiene un vínculo activo.
create unique index un_vinculo_activo on identidad.vinculo_profesional (cuenta_id) where activo;

create table identidad.especialista_adyacente (
    id uuid primary key,
    encargado_vinculo_id uuid not null references identidad.vinculo_profesional,
    adyacente_vinculo_id uuid not null references identidad.vinculo_profesional,
    asignado_en timestamptz not null,
    revocado_en timestamptz,
    check (encargado_vinculo_id <> adyacente_vinculo_id)
);
create unique index una_asignacion_vigente
    on identidad.especialista_adyacente (encargado_vinculo_id, adyacente_vinculo_id) where revocado_en is null;

create table identidad.paciente (
    id uuid primary key,
    institucion_id uuid not null references identidad.institucion,
    cuenta_id uuid not null unique references identidad.cuenta,
    codigo_interno uuid not null unique,
    encargado_vinculo_id uuid not null references identidad.vinculo_profesional,
    contexto_clinico text not null,
    creado_en timestamptz not null
);
create index on identidad.paciente (encargado_vinculo_id);

create table identidad.consentimiento (
    id uuid primary key,
    paciente_id uuid not null references identidad.paciente,
    fecha date not null,
    modalidad text not null check (modalidad in ('ESCRITO', 'DIGITAL')),
    titular text not null check (titular in ('PACIENTE', 'TERCERO')),
    tercero_nombre text,
    tercero_rut text,
    tercero_relacion text,
    registrado_por_vinculo_id uuid not null references identidad.vinculo_profesional,
    registrado_en timestamptz not null,
    revocado_en timestamptz,
    check ((titular = 'TERCERO') = (tercero_nombre is not null and tercero_rut is not null and tercero_relacion is not null))
);
create unique index un_consentimiento_vigente on identidad.consentimiento (paciente_id) where revocado_en is null;

create table identidad.credencial_activacion (
    id uuid primary key,
    cuenta_id uuid not null references identidad.cuenta,
    hash_credencial text not null unique,
    emitida_por_vinculo_id uuid not null references identidad.vinculo_profesional,
    restablece boolean not null,
    creada_en timestamptz not null,
    expira_en timestamptz not null,
    usada_en timestamptz
);
create index on identidad.credencial_activacion (cuenta_id);

create table identidad.configuracion_clinica (
    id uuid primary key,
    paciente_id uuid not null references identidad.paciente,
    version integer not null,
    articulacion text not null check (articulacion in ('RODILLA', 'CODO', 'HOMBRO')),
    movimiento text not null check (movimiento in ('FLEXION', 'ABDUCCION')),
    lado text not null check (lado in ('IZQUIERDO', 'DERECHO')),
    rango_objetivo_minimo double precision,
    rango_objetivo_maximo double precision,
    sesiones_sin_cambio integer not null,
    sesiones_con_disminucion integer not null,
    sesiones_indicadas integer not null,
    periodo_adherencia_dias integer not null,
    adherencia_visible boolean not null,
    factor_permanencia double precision not null,
    factor_velocidad double precision not null,
    duracion_minima_tramo_ms integer not null,
    autor_vinculo_id uuid not null references identidad.vinculo_profesional,
    creada_en timestamptz not null,
    unique (paciente_id, version),
    check ((rango_objetivo_minimo is null) = (rango_objetivo_maximo is null)),
    check (rango_objetivo_minimo is null
        or (rango_objetivo_minimo >= 0 and rango_objetivo_minimo < rango_objetivo_maximo and rango_objetivo_maximo <= 180))
);

create table identidad.conclusion_clinica (
    id uuid primary key,
    paciente_id uuid not null references identidad.paciente,
    autor_vinculo_id uuid not null references identidad.vinculo_profesional,
    adherida_a_id uuid references identidad.conclusion_clinica,
    observacion text not null,
    indicaciones text not null,
    estado text not null check (estado in ('BORRADOR', 'PUBLICADA')),
    creada_en timestamptz not null,
    publicada_en timestamptz,
    check ((estado = 'PUBLICADA') = (publicada_en is not null))
);
create index on identidad.conclusion_clinica (paciente_id);

-- Sin claves foráneas al paciente: el registro sobrevive a la supresión de la ficha.
create table identidad.registro_acceso (
    id uuid primary key,
    institucion_id uuid not null,
    vinculo_id uuid not null,
    paciente_id uuid not null,
    accion text not null,
    fecha_hora timestamptz not null
);
create index on identidad.registro_acceso (paciente_id, fecha_hora);

create table movimiento.sesion (
    id uuid primary key,
    institucion_id uuid not null,
    paciente_codigo uuid not null,
    especialista_vinculo_id uuid not null,
    articulacion text not null,
    movimiento text not null,
    lado text not null,
    inicio timestamptz not null,
    fin timestamptz not null,
    repeticiones_indicadas integer not null,
    con_sensor boolean not null,
    completa boolean not null,
    version_algoritmo text not null,
    incertidumbre_grados double precision not null,
    parametros jsonb not null,
    recibida_en timestamptz not null
);
create index on movimiento.sesion (paciente_codigo, inicio);

create table movimiento.metrica_sesion (
    sesion_id uuid primary key references movimiento.sesion on delete cascade,
    angulo_maximo double precision not null check (angulo_maximo between 0 and 180),
    angulo_minimo double precision not null check (angulo_minimo between 0 and 180),
    velocidad_media double precision not null,
    repeticiones_detectadas integer not null,
    senal_perdida double precision not null check (senal_perdida between 0 and 100),
    duracion_ms bigint not null,
    velocidad_media_sensor double precision,
    tiempo_en_movimiento_ms bigint
);

create table movimiento.tramo_dificultad (
    id uuid primary key default gen_random_uuid(),
    sesion_id uuid not null references movimiento.sesion on delete cascade,
    repeticion integer not null,
    desde_grados integer not null,
    hasta_grados integer not null,
    criterio text not null check (criterio in ('PERMANENCIA', 'VELOCIDAD', 'AMBOS')),
    tiempo_ms double precision not null
);
create index on movimiento.tramo_dificultad (sesion_id);

create table movimiento.serie_puntos_corporales (
    sesion_id uuid primary key references movimiento.sesion on delete cascade,
    puntos jsonb not null
);

create table movimiento.serie_inercial (
    sesion_id uuid primary key references movimiento.sesion on delete cascade,
    muestras jsonb not null
);

create table movimiento.reconstruccion_geometrica (
    sesion_id uuid primary key references movimiento.sesion on delete cascade,
    fotogramas jsonb not null
);

begin;

create table chat_messages (
    id bigint generated always as identity primary key,

    room_id bigint not null references activities(id)
        on delete restrict on update restrict,

    user_id uuid not null references users(id)
        on delete restrict on update restrict,

    text text not null,
    created_at timestamptz not null default now(),

    constraint chat_message_text_check
        check (char_length(btrim(text)) between 1 and 4000)
);

create index idx_chat_messages_room_id
    on chat_messages (room_id, id);

commit;
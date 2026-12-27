#!/usr/bin/env bash

BASE="${BASE:-http://localhost:8080}"
ADMIN_PASSWORD="${ADMIN_PASSWORD:-admin12345}"
SUF="$(date +%s)"
ALICE="alice-$SUF"
BOB="bob-$SUF"
PASS="password1"
H='Content-Type: application/json'

A="-u $ALICE:$PASS"
B="-u $BOB:$PASS"
ADM="-u admin:$ADMIN_PASSWORD"

id_of()   { sed -E 's/^\{"id":([0-9]+).*/\1/'; }
card_of() { grep -o '"card":{"id":[0-9]*' | grep -o '[0-9]*$'; }

echo -e "0.1 регистрация alice\n"
curl -i -X POST "$BASE/auth/register" -H "$H" \
  -d "{\"login\":\"$ALICE\",\"password\":\"$PASS\"}"
echo -e "\n"

echo -e "0.2 регистрация bob\n"
curl -i -X POST "$BASE/auth/register" -H "$H" \
  -d "{\"login\":\"$BOB\",\"password\":\"$PASS\"}"
echo -e "\n"

echo -e "1.1 каталог без входа (401)\n"
curl -i "$BASE/cards"
echo -e "\n"

echo -e "1.2 игроки без входа (401)\n"
curl -i "$BASE/players"
echo -e "\n"

echo -e "1.3 создать игрока без входа (401)\n"
curl -i -X POST "$BASE/players" -H "$H" -d '{"name":"ghost"}'
echo -e "\n"

echo -e "1.4 админский раздел без входа (401)\n"
curl -i "$BASE/admin/users"
echo -e "\n"

echo -e "1.5 неверный пароль (401)\n"
curl -i -u "admin:wrong" "$BASE/cards"
echo -e "\n"

echo -e "1.6 несуществующий пользователь (401)\n"
curl -i -u "nobody:$PASS" "$BASE/cards"
echo -e "\n"

echo -e "2.1 повторная регистрация того же логина (409)\n"
curl -i -X POST "$BASE/auth/register" -H "$H" \
  -d "{\"login\":\"$ALICE\",\"password\":\"$PASS\"}"
echo -e "\n"

echo -e "2.2 тот же логин в другом регистре (409)\n"
ALICE_UP=$(echo "$ALICE" | tr '[:lower:]' '[:upper:]')
curl -i -X POST "$BASE/auth/register" -H "$H" \
  -d "{\"login\":\"$ALICE_UP\",\"password\":\"$PASS\"}"
echo -e "\n"

echo -e "2.3 слишком короткий логин (400)\n"
curl -i -X POST "$BASE/auth/register" -H "$H" \
  -d '{"login":"ab","password":"password1"}'
echo -e "\n"

echo -e "2.4 недопустимые символы в логине (400)\n"
curl -i -X POST "$BASE/auth/register" -H "$H" \
  -d '{"login":"bad login!","password":"password1"}'
echo -e "\n"

echo -e "2.5 слишком короткий пароль (400)\n"
curl -i -X POST "$BASE/auth/register" -H "$H" \
  -d '{"login":"validlogin","password":"123"}'
echo -e "\n"

echo -e "2.6 нет пароля (400)\n"
curl -i -X POST "$BASE/auth/register" -H "$H" \
  -d '{"login":"validlogin"}'
echo -e "\n"

echo -e "2.7 пустое тело (400)\n"
curl -i -X POST "$BASE/auth/register" -H "$H"
echo -e "\n"

echo -e "2.8 сломанный JSON (400)\n"
curl -i -X POST "$BASE/auth/register" -H "$H" -d '{oops'
echo -e "\n"

echo -e "2.9 занять логин администратора (409)\n"
curl -i -X POST "$BASE/auth/register" -H "$H" \
  -d "{\"login\":\"admin\",\"password\":\"$PASS\"}"
echo -e "\n"

echo -e "2.10 кто я (alice) (200)\n"
curl -i $A "$BASE/auth/me"
echo -e "\n"

echo -e "2.11 кто я (admin) (200)\n"
curl -i $ADM "$BASE/auth/me"
echo -e "\n"

echo -e "3.1 alice смотрит каталог (200)\n"
curl -i $A "$BASE/cards"
echo -e "\n"

echo -e "3.2 alice смотрит LEGENDARY (200)\n"
curl -i $A "$BASE/cards?rarity=LEGENDARY"
echo -e "\n"

echo -e "3.3 alice ищет по имени Pika (200)\n"
curl -i $A "$BASE/cards?name=Pika"
echo -e "\n"

echo -e "3.4 alice смотрит карточку 1 (200)\n"
curl -i $A "$BASE/cards/1"
echo -e "\n"

echo -e "3.5 карточка не найдена (404)\n"
curl -i $A "$BASE/cards/999"
echo -e "\n"

echo -e "3.6 некорректный id карточки (400)\n"
curl -i $A "$BASE/cards/abc"
echo -e "\n"

NEWCARD='{"name":"Extra","type":"FIRE","rarity":"COMMON","art":"art"}'

echo -e "3.7 alice создаёт карточку (403)\n"
curl -i $A -X POST "$BASE/cards" -H "$H" -d "$NEWCARD"
echo -e "\n"

echo -e "3.8 alice правит карточку (403)\n"
curl -i $A -X PUT "$BASE/cards/1" -H "$H" -d "$NEWCARD"
echo -e "\n"

echo -e "3.9 alice удаляет карточку (403)\n"
curl -i $A -X DELETE "$BASE/cards/1"
echo -e "\n"

echo -e "3.10 admin создаёт карточку, каталог заполнен 5 из 5 (409)\n"
curl -i $ADM -X POST "$BASE/cards" -H "$H" -d "$NEWCARD"
echo -e "\n"

echo -e "3.11 admin удаляет LEGENDARY, она защищена (409)\n"
curl -i $ADM -X DELETE "$BASE/cards/2"
echo -e "\n"

echo -e "3.12 admin: карточка не найдена (404)\n"
curl -i $ADM -X DELETE "$BASE/cards/9999"
echo -e "\n"

echo -e "3.13 admin удаляет карточку 5 (200 или 409)\n"
curl -i $ADM -X DELETE "$BASE/cards/5"
echo -e "\n"

ASH=$(curl -s $A -X POST "$BASE/players" -H "$H" -d "{\"name\":\"ash-$SUF\"}" | id_of)
GARY=$(curl -s $B -X POST "$BASE/players" -H "$H" -d "{\"name\":\"gary-$SUF\"}" | id_of)
echo "игрок alice: $ASH, игрок bob: $GARY"

echo -e "4.1 alice создаёт ещё одного игрока (201)\n"
curl -i $A -X POST "$BASE/players" -H "$H" -d "{\"name\":\"misty-$SUF\"}"
echo -e "\n"

echo -e "4.2 дубликат имени игрока (409)\n"
curl -i $A -X POST "$BASE/players" -H "$H" -d "{\"name\":\"ash-$SUF\"}"
echo -e "\n"

echo -e "4.3 пустое имя игрока (400)\n"
curl -i $A -X POST "$BASE/players" -H "$H" -d '{"name":"   "}'
echo -e "\n"

echo -e "4.4 сломанный JSON при создании игрока (400)\n"
curl -i $A -X POST "$BASE/players" -H "$H" -d '{"name":che_dum"}'
echo -e "\n"

echo -e "4.5 пустое тело при создании игрока (400)\n"
curl -i $A -X POST "$BASE/players" -H "$H" -d ''
echo -e "\n"

echo -e "4.6 alice смотрит своего игрока (200)\n"
curl -i $A "$BASE/players/$ASH"
echo -e "\n"

echo -e "4.7 bob смотрит игрока alice (403)\n"
curl -i $B "$BASE/players/$ASH"
echo -e "\n"

echo -e "4.8 bob смотрит коллекцию игрока alice (403)\n"
curl -i $B "$BASE/players/$ASH/cards"
echo -e "\n"

echo -e "4.9 bob переименовывает игрока alice (403)\n"
curl -i $B -X PUT "$BASE/players/$ASH" -H "$H" -d '{"name":"stolen"}'
echo -e "\n"

echo -e "4.10 bob удаляет игрока alice (403)\n"
curl -i $B -X DELETE "$BASE/players/$ASH"
echo -e "\n"

echo -e "4.11 игрок не найден (404)\n"
curl -i $A "$BASE/players/999999"
echo -e "\n"

echo -e "4.12 некорректный id игрока (400)\n"
curl -i $A "$BASE/players/abc"
echo -e "\n"

echo -e "4.13 alice переименовывает своего игрока (200)\n"
curl -i $A -X PUT "$BASE/players/$ASH" -H "$H" -d "{\"name\":\"ash2-$SUF\"}"
echo -e "\n"

echo -e "4.14 публичный список игроков, видит bob (200)\n"
curl -i $B "$BASE/players"
echo -e "\n"

echo -e "4.15 подробный список у bob: только его игроки (200)\n"
curl -i $B "$BASE/players?include=cards"
echo -e "\n"

echo -e "4.16 подробный список у admin: все игроки (200)\n"
curl -i $ADM "$BASE/players?include=cards"
echo -e "\n"

echo -e "4.17 неизвестное значение include (400)\n"
curl -i $A "$BASE/players?include=friends"
echo -e "\n"

CARD=""
for i in 1 2 3 4 5 6; do
  OUT=$(curl -s $A -X POST "$BASE/players/$ASH/draw")
  CARD=$(echo "$OUT" | card_of)
done
echo "последняя выбитая карточка alice: $CARD"

echo -e "5.1 alice выбивает карточку (200)\n"
curl -i $A -X POST "$BASE/players/$ASH/draw"
echo -e "\n"

echo -e "5.2 bob выбивает карточку за игрока alice (403)\n"
curl -i $B -X POST "$BASE/players/$ASH/draw"
echo -e "\n"

echo -e "5.3 admin выбивает карточку за игрока alice (403)\n"
curl -i $ADM -X POST "$BASE/players/$ASH/draw"
echo -e "\n"

echo -e "5.4 выбить карточку несуществующему игроку (404)\n"
curl -i $A -X POST "$BASE/players/999999/draw"
echo -e "\n"

echo -e "5.5 alice смотрит свою коллекцию (200)\n"
curl -i $A "$BASE/players/$ASH/cards"
echo -e "\n"

echo -e "6.1 alice назначает избранную карточку (200)\n"
curl -i $A -X PUT "$BASE/players/$ASH/favorite" -H "$H" -d "{\"cardId\":$CARD}"
echo -e "\n"

echo -e "6.2 bob назначает избранную карточку чужому игроку (403)\n"
curl -i $B -X PUT "$BASE/players/$ASH/favorite" -H "$H" -d "{\"cardId\":$CARD}"
echo -e "\n"

echo -e "6.3 избранная: карточки нет в коллекции bob (409)\n"
curl -i $B -X PUT "$BASE/players/$GARY/favorite" -H "$H" -d "{\"cardId\":$CARD}"
echo -e "\n"

echo -e "6.4 избранная: несуществующая карточка (404)\n"
curl -i $A -X PUT "$BASE/players/$ASH/favorite" -H "$H" -d '{"cardId":9999}'
echo -e "\n"

echo -e "6.5 игрок alice с избранной карточкой и коллекцией (200)\n"
curl -i $A "$BASE/players/$ASH?include=cards"
echo -e "\n"

echo -e "6.6 удалить карточку, которая есть у игроков (409)\n"
curl -i $ADM -X DELETE "$BASE/cards/$CARD"
echo -e "\n"

echo -e "7.1 bob пытается забрать карточку у игрока alice (403)\n"
curl -i $B -X POST "$BASE/players/$ASH/transfer" -H "$H" \
  -d "{\"toPlayerId\":$GARY,\"cardId\":$CARD}"
echo -e "\n"

echo -e "7.2 alice дарит карточку игроку bob (200)\n"
curl -i $A -X POST "$BASE/players/$ASH/transfer" -H "$H" \
  -d "{\"toPlayerId\":$GARY,\"cardId\":$CARD}"
echo -e "\n"

echo -e "7.3 передать самому себе (400)\n"
curl -i $A -X POST "$BASE/players/$ASH/transfer" -H "$H" \
  -d "{\"toPlayerId\":$ASH,\"cardId\":$CARD}"
echo -e "\n"

echo -e "7.4 получатель не существует (404)\n"
curl -i $A -X POST "$BASE/players/$ASH/transfer" -H "$H" \
  -d "{\"toPlayerId\":999999,\"cardId\":$CARD}"
echo -e "\n"

echo -e "7.5 карточка не существует (404)\n"
curl -i $A -X POST "$BASE/players/$ASH/transfer" -H "$H" \
  -d "{\"toPlayerId\":$GARY,\"cardId\":9999}"
echo -e "\n"

echo -e "7.6 передача: нет полей (400)\n"
curl -i $A -X POST "$BASE/players/$ASH/transfer" -H "$H" -d '{}'
echo -e "\n"

echo -e "7.7 коллекция игрока bob после подарка (200)\n"
curl -i $B "$BASE/players/$GARY/cards"
echo -e "\n"

echo -e "8.1 alice: список пользователей (403)\n"
curl -i $A "$BASE/admin/users"
echo -e "\n"

echo -e "8.2 admin: список пользователей без хэшей паролей (200)\n"
curl -i $ADM "$BASE/admin/users"
echo -e "\n"

BOB_ID=$(curl -s $B "$BASE/auth/me" | id_of)
ALICE_ID=$(curl -s $A "$BASE/auth/me" | id_of)
echo "id пользователей: alice=$ALICE_ID, bob=$BOB_ID"

echo -e "8.3 alice сама себе даёт роль ADMIN (403)\n"
curl -i $A -X PUT "$BASE/admin/users/$ALICE_ID/role" -H "$H" -d '{"role":"ADMIN"}'
echo -e "\n"

echo -e "8.4 alice: /admin/users снова закрыт (403)\n"
curl -i $A "$BASE/admin/users"
echo -e "\n"

echo -e "8.5 admin: неизвестная роль (400)\n"
curl -i $ADM -X PUT "$BASE/admin/users/$BOB_ID/role" -H "$H" -d '{"role":"GOD"}'
echo -e "\n"

echo -e "8.6 admin: пользователь не найден (404)\n"
curl -i $ADM -X PUT "$BASE/admin/users/999999/role" -H "$H" -d '{"role":"USER"}'
echo -e "\n"

echo -e "8.7 admin: просмотр любого игрока (200)\n"
curl -i $ADM "$BASE/players/$ASH"
echo -e "\n"

echo -e "8.8 admin: переименование любого игрока (200)\n"
curl -i $ADM -X PUT "$BASE/players/$ASH" -H "$H" -d "{\"name\":\"ash3-$SUF\"}"
echo -e "\n"

echo -e "8.9 alice: передать игрока другому владельцу (403)\n"
curl -i $A -X PUT "$BASE/admin/players/$ASH/owner" -H "$H" -d "{\"userId\":$BOB_ID}"
echo -e "\n"

echo -e "8.10 admin: передать игрока другому владельцу (200)\n"
curl -i $ADM -X PUT "$BASE/admin/players/$ASH/owner" -H "$H" -d "{\"userId\":$BOB_ID}"
echo -e "\n"

echo -e "8.11 теперь игрока видит bob (200)\n"
curl -i $B "$BASE/players/$ASH"
echo -e "\n"

echo -e "8.12 а alice уже нет (403)\n"
curl -i $A "$BASE/players/$ASH"
echo -e "\n"

echo -e "8.13 admin: владелец не найден (404)\n"
curl -i $ADM -X PUT "$BASE/admin/players/$ASH/owner" -H "$H" -d '{"userId":999999}'
echo -e "\n"

echo -e "8.14 admin: нельзя лишить прав последнего администратора (409)\n"
curl -i $ADM -X PUT "$BASE/admin/users/1/role" -H "$H" -d '{"role":"USER"}'
echo -e "\n"

echo -e "8.15 admin: нельзя удалить самого себя (409)\n"
curl -i $ADM -X DELETE "$BASE/admin/users/1"
echo -e "\n"

echo -e "8.16 bob повышен до ADMIN (200)\n"
curl -i $ADM -X PUT "$BASE/admin/users/$BOB_ID/role" -H "$H" -d '{"role":"ADMIN"}'
echo -e "\n"

echo -e "8.17 bob теперь видит /admin/users (200)\n"
curl -i $B "$BASE/admin/users"
echo -e "\n"

echo -e "8.18 bob понижен обратно до USER (200)\n"
curl -i $ADM -X PUT "$BASE/admin/users/$BOB_ID/role" -H "$H" -d '{"role":"USER"}'
echo -e "\n"

echo -e "8.19 bob снова не видит /admin/users (403)\n"
curl -i $B "$BASE/admin/users"
echo -e "\n"

echo -e "8.20 alice пытается удалить пользователя (403)\n"
curl -i $A -X DELETE "$BASE/admin/users/$BOB_ID"
echo -e "\n"

echo -e "8.21 admin удаляет bob, его игроки и коллекции удаляются (200)\n"
curl -i $ADM -X DELETE "$BASE/admin/users/$BOB_ID"
echo -e "\n"

echo -e "8.22 вход под удалённым bob (401)\n"
curl -i $B "$BASE/auth/me"
echo -e "\n"

echo -e "8.23 игрок bob исчез (404)\n"
curl -i $ADM "$BASE/players/$GARY"
echo -e "\n"

MISTY_ID=$(curl -s $A "$BASE/players?name=misty-$SUF" | grep -o '"id":[0-9]*' | head -1 | grep -o '[0-9]*')
echo -e "9.1 alice удаляет своего игрока misty (200)\n"
curl -i $A -X DELETE "$BASE/players/$MISTY_ID"
echo -e "\n"

echo -e "9.2 повторное удаление gary (404)\n"
curl -i $ADM -X DELETE "$BASE/players/$GARY"
echo -e "\n"

echo -e "10.1 метод не поддерживается (405)\n"
curl -i $A -X PATCH "$BASE/cards/1"
echo -e "\n"

echo -e "10.2 несуществующий путь (404)\n"
curl -i $A "$BASE/unknown"
echo -e "\n"

echo -e "10.3 слишком большой JSON (400/413)\n"
BIG_JSON=$(printf 'a%.0s' {1..100500})
curl -i $ADM -X POST "$BASE/cards" -H "$H" \
  -d "{\"name\":\"Test\",\"type\":\"NORMAL\",\"rarity\":\"COMMON\",\"art\":\"$BIG_JSON\"}"
echo -e "\n"

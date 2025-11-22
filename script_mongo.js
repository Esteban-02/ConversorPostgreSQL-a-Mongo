// Script para crear colecciones en MongoDB

// Colección: public.ciudad
db.createCollection("ciudad", {
    validator: {
        $jsonSchema: {
            bsonType: "object",
            properties: {
                "id": { bsonType: "int" },
                "codigo": { bsonType: "string", maxLength: 30 },
                "nombre": { bsonType: "string", maxLength: 200 },
                "id_pais": { bsonType: "int" },
                "codigo_fe": { bsonType: "int" },
                "dg_fecha_accion": { bsonType: "date" },
                "dg_accion": { bsonType: "string", maxLength: 30 }
            }
        }
    }
});


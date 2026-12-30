<template>
  <div>
    <template v-for="(item, index) in options" :key="index">
      <template v-if="values.includes(item.dictValue)">
        <el-tag :type="tagType(item.listClass)" :class="item.cssClass" :disable-transitions="true" style="margin-right: 4px">
          {{ item.dictLabel }}
        </el-tag>
      </template>
    </template>
  </div>
</template>

<script>
const TAG_TYPES = ['primary', 'success', 'info', 'warning', 'danger']

export default {
  name: 'DictTag',
  props: {
    options: {
      type: Array,
      default: null
    },
    value: {
      type: [String, Number, Array],
      default: null
    },
    separator: {
      type: String,
      default: ','
    }
  },
  computed: {
    values() {
      if (this.value !== null && typeof this.value !== 'undefined') {
        return Array.isArray(this.value) ? this.value.map(String) : String(this.value).split(this.separator)
      }
      return []
    }
  },
  methods: {
    tagType(listClass) {
      return TAG_TYPES.includes(listClass) ? listClass : 'primary'
    }
  }
}
</script>
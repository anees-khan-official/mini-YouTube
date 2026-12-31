import { useCategories } from '../utils/categories.js'

export default function CategorySelect(props) {
  const CATEGORIES = useCategories()
  return (
    <label className="field">
      Category
      <select className="input" name="category" {...props}>
        {CATEGORIES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
      </select>
    </label>
  )
}
